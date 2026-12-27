package com.sqftware.gamenight.games.couronne

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The break and the first turns of a game of couronne, with a cue ring sunk by mistake, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 12, "Each has 15 rings of one color. Whoever sinks all of theirs in the corners first wins.", listOf(
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":2000,"y":-2710,"fast":6000}}""", "Ann breaks. With the cue, she shoots the cue ring at all the others in the middle."),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":186155,"x":-1680,"y":2710}}""", "Bea shoots from the line on her own side. She aims one of her rings at a corner."),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":186155,"x":-1680,"y":2710,"fast":2300}}""", ""),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":166086,"x":840,"y":2710}}""", "It fell, so she shoots again, this time into the other corner."),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":166086,"x":840,"y":2710,"fast":2300}}""", ""),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":196245,"x":-2100,"y":2710}}""", "That's two. The cue ring may start anywhere on the line, so she moves it over."),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":196245,"x":-2100,"y":2710,"fast":1500}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":330954,"x":500,"y":-2710}}""", "Too soft: it stopped short. Now it's Ann's turn, but none of her rings has a clear way."),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":330954,"x":500,"y":-2710,"fast":5000}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":338739,"x":-210,"y":-2710}}""", "So she shot hard into the middle, and one went in anyway. The next one lies free."),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":338739,"x":-210,"y":-2710,"fast":2600}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":335126,"x":-1260,"y":-2710}}""", "That fell too, and one more has a clear way to the same corner."),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":335126,"x":-1260,"y":-2710,"fast":2600}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":19603,"x":-1200,"y":-2710}}""", "Three in a row. Nothing is clear now, so she shoots hard into the middle again."),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":19603,"x":-1200,"y":-2710,"fast":6000}}""", ""),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":166495,"x":2100,"y":2710}}""", "This sank one of Bea's. It counts for Bea, and Ann's turn is over."),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":166495,"x":2100,"y":2710,"fast":2600}}""", ""),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":192753,"x":-2100,"y":2710}}""", "Bea sank an easy one. The ring that stopped short is next, and she shoots hard."),
    moved(1, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":1,"toward":192753,"x":-2100,"y":2710,"fast":4200}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":47210,"x":-1900,"y":-2710}}""", "The ring fell, but so did the cue ring. That ends her turn, and one of hers comes back."),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":47210,"x":-1900,"y":-2710,"fast":4500}}""", ""),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":19205,"x":210,"y":-2710}}""", "Ann sank two at once. She has a clear shot at one more."),
    moved(0, """{"type":"hold","pile":{"name":"board"},"held":{"type":"poolCue","seat":0,"toward":19205,"x":210,"y":-2710,"fast":2600}}""", "Ann has 9 left and Bea has 11. They go on until one of them has sunk all 15."),
))
