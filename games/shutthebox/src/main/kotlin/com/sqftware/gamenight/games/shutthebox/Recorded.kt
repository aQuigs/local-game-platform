package com.sqftware.gamenight.games.shutthebox

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Shut the Box, in which the box is shut, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 412, still = 17, "Shut as many tiles as you can. The lowest sum of those still up wins.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls 10. She can shut any tiles that add up to exactly that."),
    moved(0, """{"type":"flip","from":{"name":"tile9"},"to":{"name":"tile9"},"word":"Shut the 9"}""", "The high numbers are the hardest to shut later, so she starts with the 9."),
    moved(0, """{"type":"flip","from":{"name":"tile1"},"to":{"name":"tile1"},"word":"Shut the 1"}""", "The 1 makes it 10. Now she can roll again."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "She rolls 7, and can shut the 7 by itself."),
    moved(0, """{"type":"flip","from":{"name":"tile7"},"to":{"name":"tile7"},"word":"Shut the 7"}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "She rolls 12, and shuts the 8 and the 4."),
    moved(0, """{"type":"flip","from":{"name":"tile8"},"to":{"name":"tile8"},"word":"Shut the 8"}""", ""),
    moved(0, """{"type":"flip","from":{"name":"tile4"},"to":{"name":"tile4"},"word":"Shut the 4"}""", ""),
    moved(0, """{"type":"say","word":"Roll two"}""", "She rolls 4, but only 2, 3, 5 and 6 are up. None of them make 4, so she's stuck."),
    moved(0, """{"type":"say","word":"Done"}""", "What she has left adds up to 16, and that's her score. Bea starts with all nine up."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls 11, and shuts the 9 and the 2."),
    moved(1, """{"type":"flip","from":{"name":"tile9"},"to":{"name":"tile9"},"word":"Shut the 9"}""", ""),
    moved(1, """{"type":"flip","from":{"name":"tile2"},"to":{"name":"tile2"},"word":"Shut the 2"}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "She rolls 3, and shuts the 3."),
    moved(1, """{"type":"flip","from":{"name":"tile3"},"to":{"name":"tile3"},"word":"Shut the 3"}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "9 could be the 5 and the 4. But the 8 is harder to shut later, so it's the 8 and the 1."),
    moved(1, """{"type":"flip","from":{"name":"tile8"},"to":{"name":"tile8"},"word":"Shut the 8"}""", ""),
    moved(1, """{"type":"flip","from":{"name":"tile1"},"to":{"name":"tile1"},"word":"Shut the 1"}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Another 9. Now the 5 and the 4 come in handy."),
    moved(1, """{"type":"flip","from":{"name":"tile5"},"to":{"name":"tile5"},"word":"Shut the 5"}""", ""),
    moved(1, """{"type":"flip","from":{"name":"tile4"},"to":{"name":"tile4"},"word":"Shut the 4"}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "A 7 leaves her with only the 6."),
    moved(1, """{"type":"flip","from":{"name":"tile7"},"to":{"name":"tile7"},"word":"Shut the 7"}""", ""),
    moved(1, """{"type":"say","word":"Roll one"}""", "Once every tile above 6 is shut, one die is allowed too. She tries that, and it's a 6!"),
    moved(1, """{"type":"flip","from":{"name":"tile6"},"to":{"name":"tile6"},"word":"Shut the 6"}""", "Every tile is down, so Bea shuts the box and wins on the spot!"),
))
