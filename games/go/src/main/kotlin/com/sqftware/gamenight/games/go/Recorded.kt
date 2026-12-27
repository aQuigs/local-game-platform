package com.sqftware.gamenight.games.go

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first stones of Go, up to two captures and the two sides' first borders, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 8, "Surround more of the board than the other player. Stones go where the lines cross.", listOf(
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"e5"}}""", "Ann has black and goes first. She takes the middle, which reaches out to every side."),
    moved(1, """{"type":"play","from":{"name":"stones","seat":1},"positions":[0],"to":{"name":"f6"}}""", "Bea's white stone goes close by. Once it's placed, a stone never moves."),
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"f4"}}""", "Ann heads for the bottom of the board."),
    moved(1, """{"type":"play","from":{"name":"stones","seat":1},"positions":[0],"to":{"name":"c6"}}""", "Bea wants the top, and has a stone on each side of it now."),
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"d6"}}""", "Ann goes in between them."),
    moved(1, """{"type":"play","from":{"name":"stones","seat":1},"positions":[0],"to":{"name":"d5"}}""", "Bea cuts in between Ann's. But this stone has only two empty points beside it."),
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"c5"}}""", "Ann takes one of those. If she gets the last one too, she captures the stone."),
    moved(1, """{"type":"play","from":{"name":"stones","seat":1},"positions":[0],"to":{"name":"d7"}}""", "Bea threatens a stone of Ann's in turn. It has one empty point left as well."),
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"d4"}}""", "But Ann is first. Bea's stone has no empty point beside it now, so it's captured."),
    moved(0, """{"type":"take","from":{"name":"d5"},"to":{"name":"captured","seat":0}}""", "It comes off the board, and that gives Ann's own stone room again."),
    moved(1, """{"type":"play","from":{"name":"stones","seat":1},"positions":[0],"to":{"name":"e7"}}""", "Bea puts one beside another. Stones linked along a line can only be captured together."),
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"c7"}}""", "Ann goes after another white stone, at the left. It has one empty point left."),
    moved(1, """{"type":"play","from":{"name":"stones","seat":1},"positions":[0],"to":{"name":"c8"}}""", "Again Bea threatens back, from above."),
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"b6"}}""", "And again Ann is first."),
    moved(0, """{"type":"take","from":{"name":"c6"},"to":{"name":"captured","seat":0}}""", "Now only black stones are around the two gaps, so those points are Ann's."),
    moved(1, """{"type":"play","from":{"name":"stones","seat":1},"positions":[0],"to":{"name":"g5"}}""", "The right side is still open, so Bea goes there."),
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"g4"}}""", "Ann stops her from going farther down."),
    moved(1, """{"type":"play","from":{"name":"stones","seat":1},"positions":[0],"to":{"name":"h4"}}""", "Bea tries to get around that."),
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"h3"}}""", "Ann stops her again. The bottom is turning into Ann's part of the board."),
    moved(1, """{"type":"play","from":{"name":"stones","seat":1},"positions":[0],"to":{"name":"h5"}}""", "Bea connects her stones. The top right is turning into hers."),
    moved(0, """{"type":"play","from":{"name":"stones","seat":0},"positions":[0],"to":{"name":"b8"}}""", "Ann holds the left too. Once both pass, stones and the points they surround count."),
))
