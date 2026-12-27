package com.sqftware.gamenight.games.sequence

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Sequence for three, with a chip taken off by one jack and the last of five put down by another, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 118, still = 13, "Everyone has six cards. With three players, the first with five chips in a row wins.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"g5"}}""", "Ann plays the 6 of hearts, and puts a blue chip on a 6 of hearts on the board."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"g6"}}""", "Every card but the jacks is on the board twice. Bea covers the 7 of hearts next to Ann."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"h5"}}""", "Cy covers a 7 of clubs. After a turn, everyone draws a new card."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"e7"}}""", "Ann covers a 10 of hearts, which is on the same diagonal as her first chip."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"d6"}}""", "Bea puts her second chip in the same row as her first."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"g4"}}""", "Cy's chips are next to each other, on another diagonal."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"h4"}}""", "The 6 of clubs makes three for Ann, and the spaces in between are free."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"f6"}}""", "Bea covers one of them. It blocks Ann, and makes three in Bea's row."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"c6"}}""", "Cy blocks that row at one end."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"f6"}}""", "A jack with one eye takes a chip off the board. Ann frees the space that she needs."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"f7"}}""", "Bea doesn't cover it again. She goes for a diagonal of her own."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"f3"}}""", "Cy has three on a diagonal now."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"d8"}}""", "Ann covers an ace of diamonds, and that makes four. Only the middle one is missing."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"h6"}}""", "It takes a 2 of hearts or a jack to stop her. Bea adds to her row instead."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"d1"}}""", "Now Cy has four as well, with only one space missing."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"f6"}}""", "But Ann has a jack with two eyes, which goes on any space. That's five, and she wins!"),
))
