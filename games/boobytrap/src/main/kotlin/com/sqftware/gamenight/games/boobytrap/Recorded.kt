package com.sqftware.gamenight.games.boobytrap

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of a game for three, with a trap sprung, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 3, still = 7, "A spring bar squeezes all the pieces. Take some out, but don't let the bar jump.", listOf(
    moved(0, """{"type":"play","from":{"name":"tray"},"positions":[42],"to":{"name":"kept","seat":0},"word":"Touch"}""", "Ann picks a red piece. It's loose, so it comes right out, and is worth 3 points."),
    moved(1, """{"type":"play","from":{"name":"tray"},"positions":[12],"to":{"name":"kept","seat":1},"word":"Touch"}""", "Bea finds a loose one too. A small yellow piece is worth only 1 point, and a blue one 2."),
    moved(2, """{"type":"play","from":{"name":"tray"},"positions":[42],"to":{"name":"kept","seat":2},"word":"Touch"}""", "Cy picks a red one, but it's held tight, as the ring around it shows. It stays put."),
    moved(2, """{"type":"say","word":"Take"}""", "Cy takes it anyway. The bar moves less than a mark of its ruler, so the piece is safe."),
    moved(0, """{"type":"play","from":{"name":"tray"},"positions":[45],"to":{"name":"kept","seat":0},"word":"Touch"}""", "Now Ann has found a tight one."),
    moved(0, """{"type":"say","word":"Pass"}""", "If the trap springs, she loses 3 points. She won't risk that yet, so she passes."),
    moved(1, """{"type":"play","from":{"name":"tray"},"positions":[46],"to":{"name":"kept","seat":1},"word":"Touch"}""", "Bea's is held tight too. She wants more than her 1 point."),
    moved(1, """{"type":"say","word":"Take"}""", "She takes it, and the bar jumps! She loses 3 points, and nobody gets these pieces."),
    moved(2, """{"type":"play","from":{"name":"tray"},"positions":[42],"to":{"name":"kept","seat":2},"word":"Touch"}""", "The jump has moved all the others. This red one is loose now, so Cy has 6 points."),
    moved(0, """{"type":"play","from":{"name":"tray"},"positions":[53],"to":{"name":"kept","seat":0},"word":"Touch"}""", "Ann has only 3, and she finds another tight one."),
    moved(0, """{"type":"say","word":"Take"}""", "This time she takes the risk. The bar doesn't move at all, so she has 6 points too."),
    moved(1, """{"type":"play","from":{"name":"tray"},"positions":[16],"to":{"name":"kept","seat":1},"word":"Touch"}""", "Bea takes a loose one. Once only 3 pieces are left, whoever has the most points wins."),
))
