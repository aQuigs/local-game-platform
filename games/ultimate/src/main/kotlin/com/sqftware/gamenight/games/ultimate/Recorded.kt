package com.sqftware.gamenight.games.ultimate

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Ultimate Tic-Tac-Toe, up to a small board won by each, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 13, "Win three small boards in a line. A small board is won with three marks in a line.", listOf(
    moved(0, """{"type":"play","from":{"name":"marks","seat":0},"positions":[40],"to":{"name":"e4"}}""", "Ann is X. She picks the bottom center square of a board, which sends Bea to that board."),
    moved(1, """{"type":"play","from":{"name":"marks","seat":1},"positions":[40],"to":{"name":"f1"}}""", "Bea picks the bottom right square there, so Ann has to go in the bottom right board."),
    moved(0, """{"type":"play","from":{"name":"marks","seat":0},"positions":[39],"to":{"name":"h1"}}""", "Ann sends her back. The square that one picks is the board that the other goes in."),
    moved(1, """{"type":"play","from":{"name":"marks","seat":1},"positions":[39],"to":{"name":"e3"}}""", "Bea sends Ann to the top center board."),
    moved(0, """{"type":"play","from":{"name":"marks","seat":0},"positions":[38],"to":{"name":"e7"}}""", "Ann sends her to the bottom center once more."),
    moved(1, """{"type":"play","from":{"name":"marks","seat":1},"positions":[38],"to":{"name":"f2"}}""", "Now Bea has two in a line there. With one more, she'd win that small board."),
    moved(0, """{"type":"play","from":{"name":"marks","seat":0},"positions":[37],"to":{"name":"g4"}}""", "So Ann won't send her there again. She picks a bottom left square."),
    moved(1, """{"type":"play","from":{"name":"marks","seat":1},"positions":[37],"to":{"name":"a2"}}""", "Bea picks a middle left square, so Ann goes in the middle left board."),
    moved(0, """{"type":"play","from":{"name":"marks","seat":0},"positions":[36],"to":{"name":"c5"}}""", "Ann goes at the right, and sends Bea to the middle right board."),
    moved(1, """{"type":"play","from":{"name":"marks","seat":1},"positions":[36],"to":{"name":"g5"}}""", "Bea sends her straight back."),
    moved(0, """{"type":"play","from":{"name":"marks","seat":0},"positions":[35],"to":{"name":"b5"}}""", "Now Ann has two in a line as well. She sends Bea to the center."),
    moved(1, """{"type":"play","from":{"name":"marks","seat":1},"positions":[35],"to":{"name":"d5"}}""", "Bea sends Ann right to where she can win. But she has a plan."),
    moved(0, """{"type":"play","from":{"name":"marks","seat":0},"positions":[34],"to":{"name":"a5"}}""", "Ann wins that board, with three in a line. But her square sends Bea to the same board."),
    moved(1, """{"type":"play","from":{"name":"marks","seat":1},"positions":[34],"to":{"name":"f3"}}""", "It's already won, so Bea can go anywhere. She wins the bottom center board!"),
    moved(0, """{"type":"play","from":{"name":"marks","seat":0},"positions":[33],"to":{"name":"h8"}}""", "One board each. Ann goes on in the top right, and sends Bea to the center."),
    moved(1, """{"type":"play","from":{"name":"marks","seat":1},"positions":[33],"to":{"name":"d4"}}""", "Bea has two in a line there. The first with three small boards in a line wins."),
))
