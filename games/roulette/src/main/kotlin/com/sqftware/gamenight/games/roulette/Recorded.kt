package com.sqftware.gamenight.games.roulette

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Three spins of Roulette, with bets on a color, a dozen, four numbers and one, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 11688, still = 12, "Everyone starts with \$10,000 in chips, and bets on where the ball will stop.", listOf(
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"Red"},"most":1}""", "Ann puts \$500 on red. That's nearly half of the numbers, so it pays only what she bets."),
    moved(0, """{"type":"say","word":"Spin"}""", "She says Spin to show that she's done."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[0],"to":{"name":"17"},"most":1}""", "Bea puts \$100 on 17 alone. It's a long shot, but pays 35:1, so 35 times her bet."),
    moved(1, """{"type":"say","word":"Spin"}""", "Everyone is done, so the wheel spins."),
    moved(0, """{"type":"say","word":"Spin"}""", "27 is red, so Ann won \$500. She leaves her chip on red for the next spin."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"2nd 12"},"most":1}""", "Bea's 17 lost. Now she bets \$500 on the numbers 13 to 24, which pay 2:1."),
    moved(1, """{"type":"say","word":"Spin"}""", ""),
    moved(0, """{"type":"say","word":"Same bets"}""", "00 is green, so it isn't red or in any dozen. Both lost. Ann bets on red once more."),
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[0],"to":{"name":"17-18-20-21"},"most":1}""", "She also puts \$100 where 17, 18, 20 and 21 meet. That's a bet on all four, for 8:1."),
    moved(0, """{"type":"say","word":"Spin"}""", ""),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[0],"to":{"name":"17"},"most":1}""", "Bea goes back to 17, with \$100."),
    moved(1, """{"type":"say","word":"Spin"}""", "The wheel spins again."),
    moved(1, """{"type":"say","word":"Clear bets"}""", "17! It pays Bea \$3,500. Ann wins \$800 with her four numbers, and loses \$500 on red."),
    moved(0, """{"type":"say","word":"Clear bets"}""", "A bet that wins stays up, so both take theirs back to stop here."),
    moved(0, """{"type":"say","word":"Cash out"}""", "There's no last spin. Ann cashes out with \$10,300."),
    moved(1, """{"type":"say","word":"Cash out"}""", "Bea cashes out with \$12,900, the most, so she wins."),
))
