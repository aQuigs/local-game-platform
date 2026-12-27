package com.sqftware.gamenight.games.reversi

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Reversi, up to a corner taken with a whole line flipped, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 17, "Whoever has more discs of their color once nobody can move wins.", listOf(
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[29],"to":{"name":"f4"}}""", "Ann is black. She places a disc so that a white one is between two of hers."),
    moved(0, """{"type":"flip","from":{"name":"e4"},"to":{"name":"e4"},"word":"Flip"}""", "That traps it, so she flips it over to her color."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[29],"to":{"name":"f3"}}""", "Bea is white. She traps a black disc on a diagonal, which counts too."),
    moved(1, """{"type":"flip","from":{"name":"e4"},"to":{"name":"e4"},"word":"Flip"}""", "A disc can only go where it traps at least one."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[28],"to":{"name":"e3"}}""", "Ann traps the same one again, this time from below."),
    moved(0, """{"type":"flip","from":{"name":"e4"},"to":{"name":"e4"},"word":"Flip"}""", "It turns black again. A disc can change sides many times."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[28],"to":{"name":"d3"}}""", "Bea traps two at once: one beside her disc, and one above it."),
    moved(1, """{"type":"flip","from":{"name":"e3"},"to":{"name":"e3"},"word":"Flip"}""", "She flips both, one line at a time."),
    moved(1, """{"type":"flip","from":{"name":"d4"},"to":{"name":"d4"},"word":"Flip"}""", "With that, Bea leads by five to three."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[27],"to":{"name":"c6"}}""", "Ann traps one on a diagonal."),
    moved(0, """{"type":"flip","from":{"name":"d5"},"to":{"name":"d5"},"word":"Flip"}""", "With five to four, the lead is hers."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[27],"to":{"name":"e6"}}""", "Bea traps two in a row. A line can be any length, but can't have a gap."),
    moved(1, """{"type":"flip","from":{"name":"e5"},"to":{"name":"e5"},"word":"Flip"}""", "Both turn white, and Bea leads by seven to three."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[26],"to":{"name":"f2"}}""", "Ann goes below a white disc that already has a black one above it."),
    moved(0, """{"type":"flip","from":{"name":"f3"},"to":{"name":"f3"},"word":"Flip"}""", "Now it's five to six."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[26],"to":{"name":"b7"}}""", "Bea goes for two more. It's a mistake: a disc right by a corner lets Ann into it."),
    moved(1, """{"type":"flip","from":{"name":"c6"},"to":{"name":"c6"},"word":"Flip"}""", "For now, Bea leads by nine to three."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[25],"to":{"name":"a8"}}""", "Ann takes the corner, and traps a whole line of four."),
    moved(0, """{"type":"flip","from":{"name":"b7"},"to":{"name":"b7"},"word":"Flip"}""", "All four turn black, and Ann leads by eight to five."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[25],"to":{"name":"f5"}}""", "Bea traps one of them again. But a disc in a corner can never be trapped."),
    moved(1, """{"type":"flip","from":{"name":"e4"},"to":{"name":"e4"},"word":"Flip"}""", "It's seven each."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[24],"to":{"name":"c5"}}""", "Ann traps two on a diagonal, with a disc of hers already at its far end."),
    moved(0, """{"type":"flip","from":{"name":"d4"},"to":{"name":"d4"},"word":"Flip"}""", "Ann leads by ten to five. It goes on like this until nobody can move."),
))
