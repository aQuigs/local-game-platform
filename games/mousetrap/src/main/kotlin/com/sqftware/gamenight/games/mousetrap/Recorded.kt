package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Mouse Trap, in which two mice build a third of the trap, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 463, still = 18, "Two mice go around the board, and build a trap on the way to catch each other in.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "Ann rolls 4. Her mouse stops on a 2, which means Build in a game for two."),
    moved(0, """{"type":"hold","pile":{"name":"trap"},"held":{"type":"contraption","built":1}}""", "So she adds the first part of a mousetrap, and takes a piece of cheese for it."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "Bea lands on cheese, and takes 2 pieces. Everyone needs some later on."),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "Ann stops on another space with a 2 on it."),
    moved(0, """{"type":"hold","pile":{"name":"trap"},"held":{"type":"contraption","built":2}}""", "She puts on a stand for the gears. The trap has 24 parts, and belongs to everyone."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "Bea may build as well."),
    moved(1, """{"type":"hold","pile":{"name":"trap"},"held":{"type":"contraption","built":3}}""", "She adds a gear, and gets her cheese for it."),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "This space sends Ann's mouse 4 ahead. What the new space says doesn't count for her."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "Bea is on a Build space again."),
    moved(1, """{"type":"hold","pile":{"name":"trap"},"held":{"type":"contraption","built":4}}""", "That's the crank. Once all 24 parts are on, turning it sets off the trap."),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "Each part will then set off the next one."),
    moved(0, """{"type":"hold","pile":{"name":"trap"},"held":{"type":"contraption","built":5}}""", "The crank turns the red gear, and that one turns this yellow one."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "At the end of it all, a cage drops, and catches any mouse on the space under it."),
    moved(1, """{"type":"hold","pile":{"name":"trap"},"held":{"type":"contraption","built":6}}""", "The gears pull this stop sign back, until it snaps at whatever stands before it."),
    moved(0, """{"type":"roll","pile":{"name":"die"}}""", "Players get there at the end of the track. A cheese then pays to move another's mouse."),
    moved(0, """{"type":"hold","pile":{"name":"trap"},"held":{"type":"contraption","built":7}}""", "A lamp post goes up. The next part will hang from its arm."),
    moved(1, """{"type":"roll","pile":{"name":"die"}}""", "Whoever stops at the crank may turn it, and any mouse that's caught is out."),
    moved(1, """{"type":"hold","pile":{"name":"trap"},"held":{"type":"contraption","built":8}}""", "The stop sign will hit this boot, and it'll kick over a bucket. The last mouse left wins."),
))
