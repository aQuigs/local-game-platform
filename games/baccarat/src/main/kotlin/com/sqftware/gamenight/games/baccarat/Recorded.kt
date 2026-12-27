package com.sqftware.gamenight.games.baccarat

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Three hands of Baccarat, up to a tie, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1070, still = 10, "Everyone starts with \$10,000, and bets on which of two hands will come closer to 9.", listOf(
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"player"},"most":1}""", "One hand is called the Player's, and the other the Banker's. Ann bets \$500 on the Player."),
    moved(0, """{"type":"say","word":"Deal"}""", "She says Deal to show that she's done."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"banker"},"most":1}""", "Bea bets \$500 on the Banker. Anyone can bet on either, or on a tie."),
    moved(1, """{"type":"say","word":"Deal"}""", "5 and 4 make 9, the best there is. A jack counts nothing, so the Banker has only 6."),
    moved(0, """{"type":"say","word":"Deal"}""", "The Player won, so Ann wins as much as she bet. She leaves her chip there."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"banker"},"most":1}""", "Bea lost hers, and bets on the Banker again."),
    moved(1, """{"type":"say","word":"Deal"}""", "The Player has only 5, so it draws a third card. 5 and 6 make 11, which counts as 1."),
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"player"},"most":1}""", "The Banker drew too, and won 4 to 1. That's \$500 for Bea. Ann bets on the Player again."),
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[0],"to":{"name":"tie"},"most":1}""", "She also puts \$100 on a tie. That rarely comes, but it pays 8:1."),
    moved(0, """{"type":"say","word":"Deal"}""", ""),
    moved(1, """{"type":"say","word":"Deal"}""", "The Player stands on 6. The Banker has 3 and 8, which count as 1, so it draws."),
    moved(0, """{"type":"say","word":"Clear bets"}""", "A tie at 6! It pays Ann \$800, and nobody loses on the Player or the Banker."),
    moved(1, """{"type":"say","word":"Clear bets"}""", "There's no last hand. They take their bets back to stop here."),
    moved(0, """{"type":"say","word":"Cash out"}""", "Ann cashes out with \$10,800."),
    moved(1, """{"type":"say","word":"Cash out"}""", "Bea has \$10,000 again. Whoever has the most wins, so that's Ann."),
))
