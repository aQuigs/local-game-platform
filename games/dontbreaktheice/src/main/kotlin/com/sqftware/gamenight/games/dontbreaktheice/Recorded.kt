package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Don't Break the Ice for two, down to the last row that holds the bear, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 15, "The bear stands on the big block in the ice. Whoever makes him fall loses.", listOf(
    moved(0, """{"type":"strike","pile":{"name":"tray"},"position":1,"x":500,"y":500,"fast":10000}""", "Ann starts in a corner, far from the bear. One hard hit knocks a block right out."),
    moved(1, """{"type":"strike","pile":{"name":"tray"},"position":8,"x":1500,"y":1500,"fast":4000}""", "Bea only taps hers. It sinks a little, but her turn lasts until a block falls out."),
    moved(1, """{"type":"strike","pile":{"name":"tray"},"position":8,"x":1500,"y":1500,"fast":10000}""", "So she hits it again, hard. The blocks hold each other up, so two more fall with it."),
    moved(0, """{"type":"strike","pile":{"name":"tray"},"position":32,"x":5500,"y":5500,"fast":10000}""", "Ann goes to the opposite corner. The blocks there don't hold up the bear's."),
    moved(1, """{"type":"strike","pile":{"name":"tray"},"position":25,"x":4500,"y":4500,"fast":10000}""", ""),
    moved(0, """{"type":"strike","pile":{"name":"tray"},"position":6,"x":5500,"y":500,"fast":10000}""", "The next corner goes the same way."),
    moved(1, """{"type":"strike","pile":{"name":"tray"},"position":11,"x":4500,"y":1500,"fast":10000}""", ""),
    moved(0, """{"type":"strike","pile":{"name":"tray"},"position":27,"x":500,"y":5500,"fast":10000}""", "And the last corner too."),
    moved(1, """{"type":"strike","pile":{"name":"tray"},"position":22,"x":1500,"y":4500,"fast":10000}""", ""),
    moved(0, """{"type":"strike","pile":{"name":"tray"},"position":4,"x":3500,"y":500,"fast":10000}""", "Now every block left helps to hold up the bear. They go two at a time."),
    moved(1, """{"type":"strike","pile":{"name":"tray"},"position":24,"x":3500,"y":4500,"fast":10000}""", "Bea takes two on the far side. The others still hold the bear's block tight."),
    moved(0, """{"type":"strike","pile":{"name":"tray"},"position":19,"x":4500,"y":3500,"fast":10000}""", "Ann takes two on the right."),
    moved(1, """{"type":"strike","pile":{"name":"tray"},"position":3,"x":2500,"y":500,"fast":10000}""", "Bea takes the last two on the near side."),
    moved(0, """{"type":"strike","pile":{"name":"tray"},"position":23,"x":2500,"y":4500,"fast":10000}""", "Ann takes the last two on the far side. Now he hangs between the left and the right."),
    moved(1, """{"type":"strike","pile":{"name":"tray"},"position":17,"x":500,"y":3500,"fast":10000}""", "The two on the right are the last there. So Bea leaves them, and hits the left."),
    moved(0, """{"type":"strike","pile":{"name":"tray"},"position":16,"x":5500,"y":2500,"fast":2500}""", "One row is left to hold him, and Ann has to hit it. She taps it as lightly as she can."),
    moved(0, """{"type":"strike","pile":{"name":"tray"},"position":16,"x":5500,"y":2500,"fast":4500}""", "He stayed up, but no block fell, so it's still her turn. The next tap drops him."),
))
