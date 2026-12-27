package com.sqftware.gamenight.games.goldenballs

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Golden Balls with three players, from the first ball to split or steal, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 1633, still = 21, "Everyone has five golden balls. Each holds a sum of money, or it's a killer.", listOf(
    moved(0, """{"type":"flip","from":{"name":"ball0","seat":0},"to":{"name":"ball0","seat":0},"word":"Open"}""", "Everyone opens their two front balls for all to see. Ann's first one has \$1,100."),
    moved(1, """{"type":"flip","from":{"name":"ball0","seat":1},"to":{"name":"ball0","seat":1},"word":"Open"}""", "Bea's has \$17,500."),
    moved(2, """{"type":"flip","from":{"name":"ball0","seat":2},"to":{"name":"ball0","seat":2},"word":"Open"}""", "Cy's is a killer. At the end, one of those can cut the money to a tenth."),
    moved(0, """{"type":"flip","from":{"name":"ball1","seat":0},"to":{"name":"ball1","seat":0},"word":"Open"}""", "Ann's second ball has \$2,600."),
    moved(1, """{"type":"flip","from":{"name":"ball1","seat":1},"to":{"name":"ball1","seat":1},"word":"Open"}""", "Bea's has \$30,000, so the others want to keep her in."),
    moved(2, """{"type":"flip","from":{"name":"ball1","seat":2},"to":{"name":"ball1","seat":2},"word":"Open"}""", "And Cy's has only \$55."),
    moved(0, """{"type":"point","seat":2}""", "They say what's in their back rows. Ann has a killer there, but says that she hasn't."),
    moved(1, """{"type":"point","seat":2}""", "Then everyone votes someone out. Ann picks Cy, whose killer is in plain sight."),
    moved(2, """{"type":"point","seat":0}""", "The votes are read out, but not whose they were. Whoever has the most is out."),
    moved(2, """{"type":"say","word":"Bin my balls"}""", "Cy's five balls are binned. The other ten go on the table, with one more killer."),
    moved(1, """{"type":"take","from":{"name":"table6"},"to":{"name":"dish"}}""", "Ann and Bea take turns. First, Bea picks a ball to bin. Luckily, it had only \$35."),
    moved(1, """{"type":"take","from":{"name":"table3"},"to":{"name":"won0"}}""", "Then she picks one to win, and it has \$2,600."),
    moved(0, """{"type":"take","from":{"name":"table0"},"to":{"name":"dish"}}""", "Ann bins a killer, which is lucky too."),
    moved(0, """{"type":"take","from":{"name":"table4"},"to":{"name":"won1"}}""", "And she wins \$17,500. It all goes into one total."),
    moved(1, """{"type":"take","from":{"name":"table10"},"to":{"name":"dish"}}""", "Bea bins \$90."),
    moved(1, """{"type":"take","from":{"name":"table1"},"to":{"name":"won2"}}""", "But she wins a killer, and only a tenth of the total is left: \$2,010."),
    moved(0, """{"type":"take","from":{"name":"table9"},"to":{"name":"dish"}}""", "Ann bins \$1,100."),
    moved(0, """{"type":"take","from":{"name":"table8"},"to":{"name":"won3"}}""", "Then she wins the most there is on the table, \$30,000."),
    moved(1, """{"type":"take","from":{"name":"table7"},"to":{"name":"dish"}}""", "Bea bins \$1,400."),
    moved(1, """{"type":"take","from":{"name":"table2"},"to":{"name":"won4"}}""", "With her \$11,000, they have \$43,010 in all. Now, who gets it?"),
    moved(0, """{"type":"play","from":{"name":"choice1","seat":0},"positions":[0],"to":{"name":"plate","seat":0},"word":"Split"}""", "Both secretly pick split or steal. If both split, they share the money. Ann splits."),
    moved(1, """{"type":"play","from":{"name":"choice0","seat":1},"positions":[0],"to":{"name":"plate","seat":1},"word":"Steal"}""", "If both steal, nobody gets anything. But only Bea does, so she takes it all!"),
))
