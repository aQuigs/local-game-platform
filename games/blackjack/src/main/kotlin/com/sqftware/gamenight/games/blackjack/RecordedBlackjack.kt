package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Three hands of Blackjack, with a blackjack, a hand that goes over and a doubled bet, up to where all cash out, for a newcomer to watch. */
internal val recordedBlackjack = Recording(seats = 2, seed = 29353, still = 9, "Everyone starts with \$10,000. Get closer to 21 than the dealer without going over.", listOf(
    moved(0, """{"type":"say","word":"Bet 1K"}""", "Everyone plays against the dealer, not each other. Ann bets \$1,000."),
    moved(1, """{"type":"say","word":"Bet 500"}""", "Bea bets \$500. The dealer deals, and keeps its second card face down."),
    moved(0, """{"type":"say","word":"Hit"}""", "Ann has only 8, so one more card can't put her over 21. She hits, and gets a 9."),
    moved(0, """{"type":"say","word":"Stand"}""", "That's 17. Most cards would put her over now, so she stands and takes no more."),
    moved(1, """{"type":"say","word":"Stand"}""", "Queens count 10, so Bea stands on 20. Now the dealer has to draw up to 17 or more."),
    moved(0, """{"type":"say","word":"Next hand"}""", "The dealer went over 21, so both win as much as they bet."),
    moved(1, """{"type":"say","word":"Next hand"}""", ""),
    moved(0, """{"type":"say","word":"Bet 1K"}""", "Ann has \$11,000 now, and bets \$1,000 again."),
    moved(1, """{"type":"say","word":"Bet 500"}""", "An ace counts 11, so Ann has 21 at once: a blackjack. It pays her 1.5 times her bet."),
    moved(1, """{"type":"say","word":"Hit"}""", "The dealer shows a king, so 12 is too little for Bea. She hits, and a king puts her over."),
    moved(0, """{"type":"say","word":"Next hand"}""", "Whoever goes over loses at once, so Bea's \$500 is gone. Ann won \$1,500."),
    moved(1, """{"type":"say","word":"Next hand"}""", ""),
    moved(0, """{"type":"say","word":"Bet 1K"}""", "They bet the same once more."),
    moved(1, """{"type":"say","word":"Bet 500"}""", "Ann has 11, and any 10 or face card would make it 21."),
    moved(0, """{"type":"say","word":"Double"}""", "So she doubles her bet, for exactly one more card. It's a 10!"),
    moved(1, """{"type":"say","word":"Stand"}""", "Bea stands on 19, and the dealer has to draw again."),
    moved(0, """{"type":"say","word":"Next hand"}""", "The dealer went over once more, so Ann's doubled bet wins \$2,000."),
    moved(1, """{"type":"say","word":"Next hand"}""", ""),
    moved(0, """{"type":"say","word":"Cash out"}""", "Nobody has to play on. Ann stops while she's ahead, and cashes out with \$14,500."),
    moved(1, """{"type":"say","word":"Cash out"}""", "Once everyone has cashed out, whoever has the most wins. Bea has \$10,500, so it's Ann."),
))
