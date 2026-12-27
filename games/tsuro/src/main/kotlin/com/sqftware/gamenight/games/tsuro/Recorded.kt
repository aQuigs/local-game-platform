package com.sqftware.gamenight.games.tsuro

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Tsuro in which stones are led along by others' tiles, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 458, still = 17, "Everyone has a stone and three tiles with paths. The last stone on the board wins.", listOf(
    moved(1, """{"type":"play","from":{"name":"stone","seat":1},"positions":[0],"to":{"name":"d1 4"}}""", "First, everyone sets their stone on a mark along the edge of the board."),
    moved(2, """{"type":"play","from":{"name":"stone","seat":2},"positions":[0],"to":{"name":"f2 2"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"stone","seat":0},"positions":[0],"to":{"name":"b1 5"}}""", "Ann's is the white one."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"d1"},"word":"Lay it","turn":90}""", "Then they lay tiles in turn. Bea's goes in front of her stone, which follows the path."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"f2"},"word":"Lay it","turn":0}""", "Cy does the same. Whoever lays a tile draws a new one."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"b1"},"word":"Lay it","turn":270}""", "Ann turns her tile so that her path leads away from the edge."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"d2"},"word":"Lay it","turn":0}""", "A stone that comes to the edge is out, so everyone heads for the middle."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"f3"},"word":"Lay it","turn":270}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"b2"},"word":"Lay it","turn":180}""", "The other paths matter too. Any stone that comes to one later will follow it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"d3"},"word":"Lay it","turn":90}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"e3"},"word":"Lay it","turn":270}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"c2"},"word":"Lay it","turn":0}""", "Now Ann's stone and Cy's face the same square. Whatever Cy lays there will move both."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"d4"},"word":"Lay it","turn":0}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"c3"},"word":"Lay it","turn":0}""", "And it does. Ann's stone is led over four tiles, almost back to the edge."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"c1"},"word":"Lay it","turn":90}""", "Her own tile takes her away from there, and on over two more."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"c4"},"word":"Lay it","turn":90}""", "Bea's tile moves Cy too. Now Cy's stone and Ann's are side by side."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"b3"},"word":"Lay it","turn":90}""", "So Cy's tile moves both again. Now Cy faces the same square as Bea, who plays first."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"a3"},"word":"Lay it","turn":0}""", "Ann goes along the edge. She can't take her own stone off while another tile keeps it on."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"b4"},"word":"Lay it","turn":90}""", "Bea's tile leads Cy's stone off the board. But now she faces the same square as Ann."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"a4"},"word":"Lay it","turn":90}""", "Ann does the same to her. Only Ann's stone is still on the board, so she wins."),
))
