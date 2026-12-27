package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Nocca Nocca, where three blocks high decides it, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 20, "Get one block past the far side of the board. The first to do it wins.", listOf(
    moved(0, """{"type":"play","from":{"name":"c2"},"positions":[0],"to":{"name":"d3"}}""", "Ann moves one block a turn, to any square next to it, even diagonally."),
    moved(1, """{"type":"play","from":{"name":"b7"},"positions":[0],"to":{"name":"b6"}}""", "Bea's blocks go the other way, to get past Ann's side."),
    moved(0, """{"type":"play","from":{"name":"d2"},"positions":[0],"to":{"name":"d3"}}""", "Ann climbs onto her own block. Only the top block of a stack can move."),
    moved(1, """{"type":"play","from":{"name":"e7"},"positions":[0],"to":{"name":"e6"}}""", "Bea brings a second one out, on the other side."),
    moved(0, """{"type":"play","from":{"name":"d3"},"positions":[1],"to":{"name":"c4"}}""", "Ann goes ahead with the top one, and the one below is free again."),
    moved(1, """{"type":"play","from":{"name":"c7"},"positions":[0],"to":{"name":"b7"}}""", "Bea keeps some at home. A block that gets past all of hers can't be stopped."),
    moved(0, """{"type":"play","from":{"name":"e2"},"positions":[0],"to":{"name":"e3"}}""", "Ann brings up a third, since a block out on its own is easily held."),
    moved(1, """{"type":"play","from":{"name":"d7"},"positions":[0],"to":{"name":"e6"}}""", "Bea climbs onto her own block too."),
    moved(0, """{"type":"play","from":{"name":"d3"},"positions":[0],"to":{"name":"d4"}}""", "Now two of Ann's are side by side."),
    moved(1, """{"type":"play","from":{"name":"e6"},"positions":[1],"to":{"name":"e5"}}""", "Bea comes down from the stack, right next to one of them."),
    moved(0, """{"type":"play","from":{"name":"c4"},"positions":[0],"to":{"name":"d5"}}""", "Ann goes up beside it. Whoever climbs first now holds the other's block down."),
    moved(1, """{"type":"play","from":{"name":"b6"},"positions":[0],"to":{"name":"b5"}}""", "Bea moves up on the left, and that gives Ann the time to climb."),
    moved(0, """{"type":"play","from":{"name":"d4"},"positions":[0],"to":{"name":"e5"}}""", "Ann climbs onto Bea's block. With hers on top, it can't move."),
    moved(1, """{"type":"play","from":{"name":"e6"},"positions":[0],"to":{"name":"d5"}}""", "Bea does the same to Ann's block beside it."),
    moved(0, """{"type":"play","from":{"name":"e3"},"positions":[0],"to":{"name":"d4"}}""", "Ann brings up her third block, right behind the one that's held."),
    moved(1, """{"type":"play","from":{"name":"d5"},"positions":[1],"to":{"name":"e5"}}""", "Bea makes a stack of three to hold Ann's other block. But it's a mistake."),
    moved(0, """{"type":"play","from":{"name":"d5"},"positions":[0],"to":{"name":"d6"}}""", "That lets the first one go, and Ann moves it up. Two more steps and it's through."),
    moved(1, """{"type":"play","from":{"name":"e5"},"positions":[2],"to":{"name":"d6"}}""", "So Bea has to climb onto it, and lets the other one go instead."),
    moved(0, """{"type":"play","from":{"name":"d4"},"positions":[0],"to":{"name":"d5"}}""", "Ann comes up from behind again."),
    moved(1, """{"type":"play","from":{"name":"b7"},"positions":[0],"to":{"name":"c6"}}""", "Bea brings help from the left."),
    moved(0, """{"type":"play","from":{"name":"d5"},"positions":[0],"to":{"name":"d6"}}""", "Ann climbs on top. Three high is the most there can be, so nobody can hold this one."),
    moved(1, """{"type":"play","from":{"name":"c6"},"positions":[0],"to":{"name":"d7"}}""", "Bea steps in its way."),
    moved(0, """{"type":"play","from":{"name":"d6"},"positions":[2],"to":{"name":"d7"}}""", "Ann just climbs onto that block. From here, the next step is into the goal."),
    moved(1, """{"type":"play","from":{"name":"d6"},"positions":[1],"to":{"name":"d7"}}""", "Bea gets on top just in time. But with that, she's off Ann's first block."),
    moved(0, """{"type":"play","from":{"name":"d6"},"positions":[0],"to":{"name":"e7"}}""", "It steps around to the last row."),
    moved(1, """{"type":"play","from":{"name":"b5"},"positions":[0],"to":{"name":"b4"}}""", "None of Bea's is close enough to climb onto it, and her own run comes too late."),
    moved(0, """{"type":"play","from":{"name":"e7"},"positions":[0],"to":{"name":"c8"}}""", "Ann's block is through. One was enough."),
))
