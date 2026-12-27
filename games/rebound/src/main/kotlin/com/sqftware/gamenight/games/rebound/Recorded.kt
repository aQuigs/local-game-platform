package com.sqftware.gamenight.games.rebound

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole round, up to the push that decides it, and the start of the next, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 6, "Ann has four red pucks, and Bea has four blue ones. Each scores the line it stops on.", listOf(
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":3300,"from":500,"behind":150}""", "Ann pushes a puck up the right alley. It bounces off two cushions and rolls back down."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"toward":3570,"fast":4400,"from":500,"behind":150}""", "Bea pushes too hard. Her puck rolls past all the lines into the pit, and scores nothing."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":3750,"from":500,"behind":150}""", "Ann hits her own puck, to push it from the 20 to the 100. Her new one stops on the 20."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"toward":3560,"fast":3400,"from":500,"behind":150}""", "Bea aims for the puck on the 100. She knocks it into the pit, and takes its place."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"toward":3540,"fast":3500,"from":500,"behind":150}""", "Ann pays her back. Bea's puck drops into the pit, and Ann's stops on the 50."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"toward":3550,"fast":3300,"from":500,"behind":150}""", "Bea tries that too, but only pushes Ann's puck from the 50 to the 100."),
    moved(0, """{"type":"shoot","pile":{"name":"board"},"fast":3700,"from":500,"behind":150}""", "Ann hits her puck on the 20 once more, and now two of hers are on the 100."),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"toward":3540,"fast":3400,"from":500,"behind":150}""", "With the last puck of the round, Bea knocks both into the pit, and takes the 100 herself!"),
    moved(1, """{"type":"shoot","pile":{"name":"board"},"fast":3560,"from":500,"behind":150}""", "Bea won the round, 150 to 10, so she goes first in the next. They play until one has 500."),
))
