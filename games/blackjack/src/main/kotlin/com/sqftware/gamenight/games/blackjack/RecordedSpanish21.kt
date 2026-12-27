package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Three hands of Spanish 21, with a match, a 21 that pays more and a rescue, for a newcomer to watch. */
internal val recordedSpanish21 = Recording(seats = 1, seed = 565026, still = 8, "Ann has \$10,000. She plays against the dealer, with cards that have no 10s among them.", listOf(
    moved(0, """{"type":"say","word":"Bet 1K"}""", "She bets \$1,000 to come closer to 21 than the dealer does, without going over."),
    moved(0, """{"type":"say","word":"100 on a match"}""", "She also bets \$100 that one of her first two cards will match the one the dealer shows."),
    moved(0, """{"type":"say","word":"Hit"}""", "Her queen matches, and pays \$400. It counts 10, so Ann has 14, and takes another card."),
    moved(0, """{"type":"say","word":"Stand"}""", "That's 18. Most cards would put her over now, so she stands."),
    moved(0, """{"type":"say","word":"Next hand"}""", "The dealer had to draw up to 17 or more, but went over 21. So Ann won \$1,000."),
    moved(0, """{"type":"say","word":"Bet 1K"}""", "She bets another \$1,000."),
    moved(0, """{"type":"say","word":"No match bet"}""", "This time, she doesn't bet on a match."),
    moved(0, """{"type":"say","word":"Hit"}""", "Ann has 13, so she hits. An 8 makes 21, which always wins, whatever the dealer has."),
    moved(0, """{"type":"say","word":"Next hand"}""", "A 21 of 6, 7 and 8 even pays 3:2, so that was \$1,500 for her \$1,000."),
    moved(0, """{"type":"say","word":"Bet 1K"}""", "She bets the same once more."),
    moved(0, """{"type":"say","word":"No match bet"}""", "Ann has 11. If she gets a jack, queen or king next, that will be 21."),
    moved(0, """{"type":"say","word":"Double"}""", "So she doubles her bet, for exactly one more card. But it's only a 2."),
    moved(0, """{"type":"say","word":"Rescue"}""", "With 13, she'd win only if the dealer went over. So she rescues half of the \$2,000."),
    moved(0, """{"type":"say","word":"Next hand"}""", "She lost the other \$1,000. In Blackjack, there'd be no way back from doubling."),
    moved(0, """{"type":"say","word":"Cash out"}""", "There's no last hand. Ann cashes out with \$11,900, more than she came with."),
))
