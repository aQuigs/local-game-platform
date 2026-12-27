package com.sqftware.gamenight.games.blokus

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first six rounds of Blokus, up to Ann slipping past Cy to a side with room to spare, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 1, still = 21, "Everyone has the same 21 pieces. At the end, whoever has the fewest squares left wins.", listOf(
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":0,"laid":{"set":0,"shape":"W","lie":3,"x":17}}""", "Ann is blue and goes first. Her first piece has to cover a corner of the board."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":1,"laid":{"set":1,"shape":"W","x":17,"y":17}}""", "Bea, Cy and Dee each start from a corner of their own."),
    moved(2, """{"type":"lay","pile":{"name":"board"},"set":2,"laid":{"set":2,"shape":"W"}}""", ""),
    moved(3, """{"type":"lay","pile":{"name":"board"},"set":3,"laid":{"set":3,"shape":"W","lie":1,"y":17}}""", ""),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":0,"laid":{"set":0,"shape":"Z5","lie":4,"x":14,"y":3}}""", "Ann's next piece has to touch her own at a corner, but may never touch it along a side."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":1,"laid":{"set":1,"shape":"Z5","lie":5,"x":14,"y":14}}""", "Everyone heads for the middle first, since from there they can go anywhere."),
    moved(2, """{"type":"lay","pile":{"name":"board"},"set":2,"laid":{"set":2,"shape":"Z5","lie":5,"x":3,"y":3}}""", ""),
    moved(3, """{"type":"lay","pile":{"name":"board"},"set":3,"laid":{"set":3,"shape":"N","lie":4,"x":3,"y":15}}""", "The big pieces go first. They're hard to fit in once the board fills up."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":0,"laid":{"set":0,"shape":"L5","x":10,"y":6}}""", "Ann gets to the middle."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":1,"laid":{"set":1,"shape":"N","x":10,"y":12}}""", "Bea gets there too, from below."),
    moved(2, """{"type":"lay","pile":{"name":"board"},"set":2,"laid":{"set":2,"shape":"L5","lie":3,"x":6,"y":6}}""", "Cy comes down from the other corner."),
    moved(3, """{"type":"lay","pile":{"name":"board"},"set":3,"laid":{"set":3,"shape":"V5","lie":3,"x":7,"y":12}}""", "Dee's piece lies right beside Bea's. Only pieces of the same color can't touch like that."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":0,"laid":{"set":0,"shape":"V5","lie":3,"x":7,"y":8}}""", "Every free corner of Ann's pieces is a place to build from, and here she gets several."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":1,"laid":{"set":1,"shape":"I5","x":5,"y":11}}""", "Bea lays a long piece under it. Now Ann has only one gap to go down through."),
    moved(2, """{"type":"lay","pile":{"name":"board"},"set":2,"laid":{"set":2,"shape":"F","x":3,"y":10}}""", "Cy turns to the left, where nobody is yet."),
    moved(3, """{"type":"lay","pile":{"name":"board"},"set":3,"laid":{"set":3,"shape":"Y","lie":3,"x":10,"y":8}}""", "Dee goes through that gap, between two of Bea's pieces, and closes it to Ann."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":0,"laid":{"set":0,"shape":"Y","lie":6,"x":6,"y":4}}""", "The way down is shut, so Ann turns left too, along Cy's pieces."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":1,"laid":{"set":1,"shape":"L5","lie":2,"x":7,"y":14}}""", "Bea shuts Dee in from below."),
    moved(2, """{"type":"lay","pile":{"name":"board"},"set":2,"laid":{"set":2,"shape":"I5","x":6,"y":3}}""", "Cy covers two of the corners that Ann could have built on."),
    moved(3, """{"type":"lay","pile":{"name":"board"},"set":3,"laid":{"set":3,"shape":"Z5","lie":5,"x":12,"y":11}}""", "Dee goes around the other side, into Bea's part of the board."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":0,"laid":{"set":0,"shape":"N","lie":6,"x":2,"y":6}}""", "Two of Cy's pieces touch only at a corner, so Ann can slip through between them."),
    moved(1, """{"type":"lay","pile":{"name":"board"},"set":1,"laid":{"set":1,"shape":"Y","lie":3,"x":15,"y":10}}""", "Bea blocks Dee's way to the right."),
    moved(2, """{"type":"lay","pile":{"name":"board"},"set":2,"laid":{"set":2,"shape":"T5","lie":1,"x":11,"y":3}}""", "Cy gets into the space beside Ann's first pieces, before she can fill it."),
    moved(3, """{"type":"lay","pile":{"name":"board"},"set":3,"laid":{"set":3,"shape":"L5","x":13,"y":9}}""", "So Dee goes around Bea's piece from above."),
    moved(0, """{"type":"lay","pile":{"name":"board"},"set":0,"laid":{"set":0,"shape":"I5","lie":1,"x":1,"y":8}}""", "Ann has made it to the left side, where there's still room for many more pieces."),
))
