package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole round of table shuffleboard, up to the weight that decides it, for a newcomer to watch. */
internal val recordedTableShuffleboard = Recording(seats = 2, seed = 2, still = 6, "Each side slides four weights. Only the side with one nearest the far end scores.", listOf(
    moved(1, """{"type":"shoot","pile":{"name":"board"},"fast":2189,"from":227,"behind":150}""", "Bea slides the first weight. The farther it goes the better, but it mustn't fall off."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":2272,"from":826,"behind":150}""", "It stopped on the 2. Ann aims for the 3, the last zone before the end."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"fast":2900,"from":783,"behind":150}""", "Ann's lies on the 3. Bea slides hers hard, to knock it off."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":2700,"from":641,"behind":150}""", "It worked, and Bea's stayed on the 3. Now Ann tries to knock that one off."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"fast":1943,"from":999,"behind":150}""", "She missed, and her weight fell off the end. Bea puts one in front of hers, as a guard."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":2278,"from":636,"behind":150}""", "Ann goes past the guard, for a place on the 3 that's even nearer the end."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"fast":2700,"from":641,"behind":150}""", "Ann's is nearest the end now, so only she would score. Bea has to knock it off."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":2307,"from":0,"behind":150}""", "She did. Ann wants the last weight to hang over the end, which is worth 4 points."),
))
