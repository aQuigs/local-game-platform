package com.sqftware.gamenight.games.horseracing

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One race of Horse Racing, with bets to win, to show and on two horses at once, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 745, still = 7, "Everyone starts with \$10,000. Next to each horse is what a bet on it pays.", listOf(
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"Win4"},"most":1}""", "Ann bets \$500 on Whoa Nelly to win. At 7-2, she'd win \$7 for every \$2 she bets."),
    moved(0, """{"type":"play","from":{"name":"number4","seat":0},"positions":[0],"to":{"name":"pick1","seat":0},"most":1}""", "She also picks which horses will come in first and second. Whoa Nelly is her first pick."),
    moved(0, """{"type":"play","from":{"name":"number1","seat":0},"positions":[0],"to":{"name":"pick2","seat":0},"most":1}""", "Leftover Lasagna is her second."),
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[0],"to":{"name":"Quinella"},"most":1}""", "She puts \$100 on the Quinella: that those two come in first and second, in any order."),
    moved(0, """{"type":"say","word":"Race"}""", "She says Race to show that she's done."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"Win1"},"most":1}""", "Bea bets \$500 on Leftover Lasagna to win."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"Show7"},"most":1}""", "She also bets \$500 on the favorite, Avocado Toast, to show: to be one of the first three."),
    moved(1, """{"type":"say","word":"Race"}""", "They run: Whoa Nelly is number 4, Leftover Lasagna 1, and Avocado Toast 7."),
    moved(1, """{"type":"say","word":"Cash out"}""", "Leftover Lasagna won by a nose: \$1,250 for Bea. Avocado Toast was third, for \$100."),
    moved(0, """{"type":"say","word":"Cash out"}""", "Ann's Whoa Nelly came in second. She lost that bet, but won \$700 on the Quinella."),
))
