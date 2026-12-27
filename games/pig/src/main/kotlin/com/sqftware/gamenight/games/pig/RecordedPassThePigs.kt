package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Pass the Pigs, with most ways to land, a pig out and makin' bacon, for a newcomer to watch. */
internal val recordedPassThePigs = Recording(seats = 2, seed = 185757, still = 9, "Roll two little pigs and score for how they land. The first to 100 points wins.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "A pig on its back is a Razorback, for 5 points. The one on its side adds nothing."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "A pig on its feet is a Trotter, for another 5. That makes 10 in this turn."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Another Razorback makes it 15."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "A pig that leans on its snout is a Snouter, for 10. That makes 25."),
    moved(0, """{"type":"say","word":"Pass"}""", "A bad roll would lose it all, so Ann passes the pigs and adds the 25 to her score."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls two Trotters. A pair counts double, so that's 20 points at once!"),
    moved(1, """{"type":"say","word":"Pass"}""", "That's plenty for one turn, so she passes the pigs and keeps it."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Both of Ann's pigs lie on the same side. That's a Sider, for only 1 point."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "A Trotter and a Razorback add 10."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Another Razorback makes it 16."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Both lie on their sides, but only one shows its dot. Ann pigs out, and loses the 16."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea starts with a Trotter, for 5."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "A Sider makes it 6. It counts with both dots up as well."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "The pigs touch! That's makin' bacon. Bea loses this turn's 6, and her 20 as well."),
))
