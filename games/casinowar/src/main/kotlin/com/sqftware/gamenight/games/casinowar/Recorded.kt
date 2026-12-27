package com.sqftware.gamenight.games.casinowar

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Three hands of Casino War, with a war won and one lost, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 148018, still = 7, "Everyone starts with \$10,000, and bets on a single card against the dealer's.", listOf(
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"card"},"most":1}""", "Ann bets \$500 that her card will be higher than the dealer's."),
    moved(0, """{"type":"say","word":"Deal"}""", ""),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"card"},"most":1}""", "Bea bets \$500 too."),
    moved(1, """{"type":"say","word":"Deal"}""", "Ann gets a 10 and Bea a 4. Then comes the dealer's card, a 6."),
    moved(0, """{"type":"say","word":"Deal"}""", "The 10 beats the 6, so Ann wins \$500. Her bet stays up for the next hand."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"card"},"most":1}""", "Bea's 4 was lower, so she lost hers. She bets again."),
    moved(1, """{"type":"say","word":"Deal"}""", "Aces are high, so Bea wins. But Ann's 9 ties the dealer's."),
    moved(0, """{"type":"say","word":"Go to war"}""", "She could surrender, for half her bet back. Instead, she bets \$500 more to go to war."),
    moved(1, """{"type":"say","word":"Deal"}""", "Three cards were put aside, then Ann and the dealer got another. Her queen beats a 3."),
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[0],"to":{"name":"tie"},"most":1}""", "A war pays only on its second bet, so \$500. Now Ann also bets \$100 on a tie, for 10:1."),
    moved(0, """{"type":"say","word":"Deal"}""", "Her 5 beats a 3, so she wins \$500, but loses the \$100. This time, Bea ties."),
    moved(1, """{"type":"say","word":"Go to war"}""", "Bea goes to war as well, with \$500 more."),
    moved(0, """{"type":"say","word":"Clear bets"}""", "Bea's new card is only a 3 again, against a 10. So she loses both bets."),
    moved(0, """{"type":"say","word":"Cash out"}""", "There's no last hand. Ann cashes out with \$11,400."),
    moved(1, """{"type":"say","word":"Cash out"}""", "Bea has \$9,000, so Ann has the most and wins."),
))
