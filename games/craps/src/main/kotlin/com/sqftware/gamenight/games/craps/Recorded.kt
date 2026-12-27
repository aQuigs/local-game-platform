package com.sqftware.gamenight.games.craps

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Two rounds of Craps, with a point made and a seven-out, and bets with the shooter and against, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 8412, still = 7, "Everyone starts with \$10,000. One player rolls the dice, and everyone can bet on them.", listOf(
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"Pass line"},"most":1}""", "Ann rolls, so she's the shooter, and has to bet first: \$500 on the Pass Line."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"Pass line"},"most":1}""", "Bea puts \$500 there too. Everyone bets against the house, so both can win."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "This is the come-out roll, where a 7 or 11 wins for the Pass Line. It's a 7!"),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Both won \$500, and their bets stay up. Now Ann rolls a 10, which becomes the point."),
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"Pass line odds"},"most":1}""", "A 10 has to come again before a 7. Ann puts \$500 more on that, which pays 2:1."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"Place 5"},"most":1}""", "Bea bets \$500 that a 5 comes before a 7. That pays 7:5."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "It's a 5, so Bea wins \$700. That bet stays up too."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "An 8 is neither the point nor a 7, so nothing happens to their bets."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "A 10, the point! Both win \$500 on the Pass Line, and Ann \$1,000 more."),
    moved(1, """{"type":"say","word":"Clear bets"}""", "Now a new come-out starts. Bea takes back her bets first."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"Don't pass"},"most":1}""", "She puts \$500 on Don't Pass this time, so she bets against the shooter."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "The new point is 5. If a 7 comes before it, Bea wins."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "A 7 comes first. The Pass Line loses, but Don't Pass wins, so Bea gets \$500."),
    moved(0, """{"type":"say","word":"Cash out"}""", "After a 7, the dice pass to the next player. Ann stops here, with \$11,500."),
    moved(1, """{"type":"say","word":"Clear bets"}""", "Bea could roll now, but takes her bet back."),
    moved(1, """{"type":"say","word":"Cash out"}""", "She cashes out as well. She has \$12,200, the most, so she wins."),
))
