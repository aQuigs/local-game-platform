package com.sqftware.gamenight.games.paperfootball

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first two turns of each player, with touchdowns, kicks and a field goal, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 2, "Flick the paper ball until a corner of it hangs over the far edge of the desk.", listOf(
    moved(0, """{"type":"flick","pile":{"name":"desk"},"aside":150,"ahead":3100}""", "Ann has four tries to get to the far edge. The faster her finger, the farther it goes."),
    moved(0, """{"type":"flick","pile":{"name":"desk"},"aside":-60,"ahead":1330}""", "A soft flick, and a corner of the ball hangs over the edge. That makes a touchdown."),
    moved(0, """{"type":"flick","pile":{"name":"desk"},"aside":40,"ahead":2500}""", "Now she kicks it between Bea's two fingers and over her thumbs, for 1 point more."),
    moved(1, """{"type":"flick","pile":{"name":"desk"},"aside":-200,"ahead":4000}""", "Bea flicks from the other side, but too hard. The ball falls off, and that try is gone."),
    moved(1, """{"type":"flick","pile":{"name":"desk"},"aside":-250,"ahead":2600}""", "The ball goes back. She takes more care now, and stops well short of the edge."),
    moved(1, """{"type":"flick","pile":{"name":"desk"},"aside":100,"ahead":1000}""", "Her third try is too soft. That leaves her only one."),
    moved(1, """{"type":"say","word":"Field goal"}""", "On the last try she may kick instead. From this far, that's surer than a touchdown."),
    moved(1, """{"type":"flick","pile":{"name":"desk"},"ahead":2500}""", "Through the fingers! It's worth less than a touchdown, but better than nothing."),
    moved(0, """{"type":"flick","pile":{"name":"desk"},"ahead":3380}""", "Ann gets all the way to the edge with a single flick, for another touchdown."),
    moved(0, """{"type":"flick","pile":{"name":"desk"},"aside":500,"ahead":2500}""", "But this time her kick goes wide, so there's no extra point."),
    moved(1, """{"type":"flick","pile":{"name":"desk"},"aside":-200,"ahead":3000}""", "Bea gets close to the edge with her first try."),
    moved(1, """{"type":"flick","pile":{"name":"desk"},"ahead":1505}""", "A soft flick makes it a touchdown for her too."),
    moved(1, """{"type":"flick","pile":{"name":"desk"},"aside":-30,"ahead":2300}""", "Her kick is good, for 10 points to Ann's 13. After five turns each, most points win."),
))
