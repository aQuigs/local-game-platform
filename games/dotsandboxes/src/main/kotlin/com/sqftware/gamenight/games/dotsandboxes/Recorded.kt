package com.sqftware.gamenight.games.dotsandboxes

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first lines of Dots and Boxes, up to a turn that closes four of them, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 14, "Close more boxes than the other player.", listOf(
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"f7"}}""", "Ann goes first. She draws a line between two dots that are next to each other."),
    moved(1, """{"type":"play","from":{"name":"pen","seat":1},"positions":[0],"to":{"name":"i6"}}""", "Then it's Bea's turn. A line can go across or down."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"d5"}}""", "Whoever draws the last side of a box gets it, so nobody wants to draw a third side."),
    moved(1, """{"type":"play","from":{"name":"pen","seat":1},"positions":[0],"to":{"name":"c2"}}""", "For now, that's easy. Bea draws hers where there's nothing yet."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"i8"}}""", "Ann makes a wall longer."),
    moved(1, """{"type":"play","from":{"name":"pen","seat":1},"positions":[0],"to":{"name":"f5"}}""", "This gives a box its second side, which is still safe."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"j9"}}""", "Ann draws one near the edge."),
    moved(1, """{"type":"play","from":{"name":"pen","seat":1},"positions":[0],"to":{"name":"g8"}}""", "Now there's a passage, with a wall on each side."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"d7"}}""", "Ann makes it longer."),
    moved(1, """{"type":"play","from":{"name":"pen","seat":1},"positions":[0],"to":{"name":"h5"}}""", "Bea does too, around a corner. Four boxes along it have two sides each now."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"e10"}}""", "Ann stays away from them."),
    moved(1, """{"type":"play","from":{"name":"pen","seat":1},"positions":[0],"to":{"name":"h9"}}""", "Bea makes a wall longer. It's a mistake, since it's the third side of a box."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"h7"}}""", "Ann draws the fourth side. She gets the box, and draws again."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"g6"}}""", "Her last line was also the third side of the next box, so she closes that too."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"e6"}}""", "And the one after that."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"c6"}}""", "Four boxes in one turn! But whoever closes a box also has to draw again."),
    moved(0, """{"type":"play","from":{"name":"pen","seat":0},"positions":[0],"to":{"name":"b3"}}""", "So Ann draws a line that gives nothing away."),
    moved(1, """{"type":"play","from":{"name":"pen","seat":1},"positions":[0],"to":{"name":"k4"}}""", "Once every line left gives something away, someone has to open such a passage."),
))
