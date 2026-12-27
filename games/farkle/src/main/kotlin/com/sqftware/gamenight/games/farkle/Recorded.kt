package com.sqftware.gamenight.games.farkle

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Farkle, with a bank, a Farkle and hot dice, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 8302, still = 8, "Roll six dice, set aside what scores, and be the first to 10,000 points.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls 4, 5, 6, 2, 6 and 4. Only the 5 scores: 50 points. A 1 would score 100."),
    moved(0, """{"type":"play","from":{"name":"dice"},"positions":[1],"to":{"name":"kept"},"word":"Keep 50, roll 5"}""", "She keeps it and rolls the other five. Three 6s score 600, and the 1 another 100."),
    moved(0, """{"type":"say","word":"Bank 750"}""", "Ann stops and banks all 750. A first bank has to be at least 500."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls three 3s and a 1, worth 400. That's short of 500, so she can't bank yet."),
    moved(1, """{"type":"play","from":{"name":"dice"},"positions":[2,3,4,5],"to":{"name":"kept"},"word":"Keep 400, roll 2"}""", "She has to roll the last two. A 5 makes it 450, which is still too little."),
    moved(1, """{"type":"play","from":{"name":"dice"},"positions":[0],"to":{"name":"kept"},"word":"Keep 50, roll 1"}""", "Her last die is a 3, which scores nothing. That's a Farkle! Bea loses all 450 points."),
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "Cy rolls two 1s and a 5, worth 250."),
    moved(2, """{"type":"play","from":{"name":"dice"},"positions":[0,2,3],"to":{"name":"kept"},"word":"Keep 250, roll 3"}""", "Cy keeps them and rolls three 6s! Now all six dice score, which is called hot dice."),
    moved(2, """{"type":"play","from":{"name":"dice"},"positions":[0,1,2],"to":{"name":"kept"},"word":"Keep 600, roll all 6"}""", "So Cy may roll all six again. Four 2s are worth 1,000, and the 5 another 50."),
    moved(2, """{"type":"say","word":"Bank 1,900"}""", "Cy banks 1,900 rather than risk it all on the one die left."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls three 3s and a 1, worth 400. This time, she can bank any amount."),
    moved(0, """{"type":"say","word":"Bank 400"}""", "She does. Once someone reaches 10,000, everyone else has one last turn to beat them."),
))
