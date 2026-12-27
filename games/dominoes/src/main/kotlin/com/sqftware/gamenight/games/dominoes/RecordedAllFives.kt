package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One hand of All Fives, with a spinner that is played on all four sides, for a newcomer to watch. */
internal val recordedAllFives = Recording(seats = 3, seed = 32, still = 13, "Everyone has seven tiles. Score by making the open ends add up to a multiple of 5.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"start"}}""", "The highest double starts. That's Ann's double 5, and its 10 dots score 10 at once."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[6],"to":{"name":"left"}}""", "Bea's 5-4 goes 5 against 5. A 4 and the double 5 are open: 14, which scores nothing."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[6],"to":{"name":"right"}}""", "With Cy's 6-5, the open ends are a 4 and a 6. They make 10, so Cy scores 10."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"right"}}""", "Ann covers the 6 with her 6-1. The 4 and the 1 make 5, for 5 points."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"left"}}""", "A double counts both halves, so with Bea's double 4, the ends make 9: no points."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"up"}}""", "The first double is the spinner. Once both its sides are covered, it goes up and down too."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"left"}}""", "Ann's 4-3 covers the double 4. The ends are 3, 1 and 1 now: 5 points."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4],"to":{"name":"right"}}""", "Bea's 4-1 makes 8, so no points again."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[4],"to":{"name":"right"}}""", "Cy covers that 4 with the 6-4. Now 3, 6 and 1 make 10."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"left"}}""", "Ann has nothing that would score, so she just gets rid of a tile."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"up"}}""", "Bea's double 1 counts as 2. With the 2 and the 6, that makes 10."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"down"}}""", "Cy plays below the spinner. A blank adds nothing, so the ends still make 10."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"down"}}""", "Neither does Ann's double blank. So she scores 10 as well!"),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"up"}}""", "Bea's 3-1 makes it 11."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"up"}}""", "Cy's 5-3 makes it 13."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"left"}}""", "Ann turns the 2 into a 4. Now 4, 6, 5 and 0 make 15, her best score yet."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"left"}}""", "Bea's 4-0 makes 11. She needs to hurry, as Ann has one tile left."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"up"}}""", "Cy's 5-2 leaves a 2 open. That's just what Ann needs."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"up"},"most":1,"word":"Domino!"}""", "Ann goes out, and the others' 3 dots round to 5 more points. The first to 150 wins."),
))
