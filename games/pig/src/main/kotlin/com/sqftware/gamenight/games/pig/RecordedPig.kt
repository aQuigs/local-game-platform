package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Pig, with 20 points held and 14 lost to a 1, for a newcomer to watch. */
internal val recordedPig = Recording(seats = 2, seed = 61824, still = 8, "Roll one die as often as you like in a turn. The first to 100 points wins.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls a 6. That's 6 points for this turn, but they aren't safe yet."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "She rolls again, and a 5 makes it 11."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Another 5 makes it 16."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "And a 4 makes it 20."),
    moved(0, """{"type":"say","word":"Hold"}""", "A 1 would lose it all, so she holds. Now the 20 points are hers to keep."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea's turn. She rolls a 3."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "A 5 makes it 8. That's not much to lose, so she'll roll again."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "A 6 makes it 14."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Only one roll in six is bad, so she goes on. But it's a 1, and she loses all 14!"),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann starts with a 1, so her turn is over at once. The 20 she held are still safe."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea tries again, and rolls a 6."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "A 5 makes it 11."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "A 6 makes it 17."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Another 6 makes it 23."),
    moved(1, """{"type":"say","word":"Hold"}""", "Most players stop once they have 20 or so. Bea does too, and leads 23 to 20."),
))
