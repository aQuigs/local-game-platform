package com.sqftware.gamenight.games.threecardpoker

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Three hands of Three Card Poker, with a fold, a dealer who doesn't qualify and a straight, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 40879, still = 16, "Everyone starts with \$10,000, and tries to beat the dealer with three cards.", listOf(
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"ante","seat":0},"most":1}""", "Ann puts \$500 on the Ante, before she sees any cards."),
    moved(0, """{"type":"say","word":"Deal"}""", ""),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"ante","seat":1},"most":1}""", "Bea does the same."),
    moved(1, """{"type":"say","word":"Deal"}""", "Everyone gets three cards, and so does the dealer. Ann has a pair of 4s."),
    moved(0, """{"type":"say","word":"Play"}""", "That's good with only three cards. She plays, and has to bet another \$500 for it."),
    moved(1, """{"type":"say","word":"Fold"}""", "Bea folds, as players do with a weak hand. She loses her Ante, but bets no more."),
    moved(0, """{"type":"say","word":"Deal"}""", "Ann's pair beats king high. She wins \$500 on the Ante, and \$500 on the Play."),
    moved(1, """{"type":"play","from":{"name":"rack"},"positions":[1],"to":{"name":"ante","seat":1},"most":1}""", "Ann's Ante stays up. Bea bets a new one."),
    moved(1, """{"type":"say","word":"Deal"}""", "This time, Ann's best card is a queen."),
    moved(0, """{"type":"say","word":"Play"}""", "That's about the weakest hand that's still worth playing, so she does."),
    moved(1, """{"type":"say","word":"Play"}""", "The dealer has only 7 high, but needs queen high or better to qualify."),
    moved(0, """{"type":"play","from":{"name":"rack"},"positions":[0],"to":{"name":"pair_plus","seat":0},"most":1}""", "So the Ante wins, and the Play only comes back. Now Ann puts \$100 on Pair Plus too."),
    moved(0, """{"type":"say","word":"Deal"}""", "That's a bet that she'll have a pair or better, whatever the dealer has."),
    moved(1, """{"type":"say","word":"Deal"}""", "6, 7 and 8 make a straight! Pair Plus pays 6:1 for that."),
    moved(0, """{"type":"say","word":"Play"}""", "Ann plays, of course. With a straight, that wins a bonus too."),
    moved(1, """{"type":"say","word":"Play"}""", "Bea also plays, and the dealer turns up ace high."),
    moved(0, """{"type":"say","word":"Clear bets"}""", "The straight wins Ann \$2,100 in all. Bea's ace and jack lose to the dealer's ace and king."),
    moved(1, """{"type":"say","word":"Cash out"}""", "There's no last hand. Bea cashes out with \$9,000."),
    moved(0, """{"type":"say","word":"Cash out"}""", "Ann cashes out with \$13,600. That's the most, so she wins."),
))
