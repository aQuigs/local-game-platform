package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole frame of deck shuffleboard, up to the last disc that turns it, for a newcomer to watch. */
internal val recordedDeckShuffleboard = Recording(seats = 2, seed = 1, still = 6, "They take turns to push four discs each down the court. The first to 75 points wins.", listOf(
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":2901,"from":619,"behind":0}""", "Ann, in yellow, aims for an 8. Discs count only once all eight are down the court."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"fast":3650,"from":619,"behind":0}""", "It lies on the 8. Bea pushes harder, to knock it into the 10 off, which costs Ann 10."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":2533,"from":500,"behind":0}""", "It worked, and Bea's own disc is on the 8. Ann aims for the 10, at the tip."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"fast":4000,"from":398,"behind":0}""", "She got it. Bea pushes hard, to knock that one away as well."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":2117,"from":500,"behind":0}""", "She missed, and her disc slid off the end. Ann puts one in front of her 10, as a guard."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"fast":2880,"from":368,"behind":0}""", "Bea can't get at the 10 now, so she goes for the other 8."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":3640,"from":368,"behind":0}""", "Ann does what Bea did: she knocks that one into the 10 off."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"fast":3950,"from":368,"behind":0}""", "Ann's disc has taken its place on the 8. Bea has the last one, and pushes hard at it."),
))
