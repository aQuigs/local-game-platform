package com.sqftware.gamenight.games.ginrummy

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One hand of Gin Rummy, up to a knock and what the other player lays off on it, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 112, still = 18, "Both are dealt 10 cards. They collect sets of one rank, and runs in a row of one suit.", listOf(
    moved(0, """{"type":"flip","from":{"name":"discard"},"to":{"name":"hand","seat":0}}""", "The first card turned up is on offer. Ann takes the 5 of clubs, for a set of three 5s."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"discard"}}""", "Then she has to discard one. The 9 of hearts is the highest card that fits nothing."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws from the deck instead."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"discard"}}""", "She discards the king of diamonds. At the end, it would count 10 against her."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws the 4 of diamonds. With her 3 and 5, that's a run."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"discard"}}""", "She discards the 8 of diamonds, now the highest that fits nothing."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws a card."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[6],"to":{"name":"discard"}}""", "Any card in no meld counts against its player, so the 9 of spades goes too."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws the 6 of spades, which makes no meld."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[7],"to":{"name":"discard"}}""", "She discards the 7 of hearts."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws a card."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[10],"to":{"name":"discard"}}""", "She discards the 7 of clubs."),
    moved(0, """{"type":"flip","from":{"name":"discard"},"to":{"name":"hand","seat":0}}""", "Ann can use that. She takes it, for a run of the 5, 6 and 7 of clubs."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[9],"to":{"name":"discard"}}""", "Her 5s go in two runs now, since a card counts in one meld only. The 6 of spades goes."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws a card."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[10],"to":{"name":"discard"}}""", "She has no use for the king of spades."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws a third ace, and so has a third meld."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6],"to":{"name":"knock"},"word":"Knock"}""", "Only a 4 will be left over. With 10 or less she may knock, and that ends the hand."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2,6,7],"to":{"name":"meld1","seat":1}}""", "Bea lays the one meld she has, a set of 2s."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[6],"to":{"name":"meld1","seat":0},"word":"Lay off"}""", "She can also add cards to Ann's melds, so that they don't count. Her 6 goes on a run."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"meld3","seat":0},"word":"Lay off"}""", "Her ace goes with Ann's. She's left with 36 to Ann's 4, so Ann scores the difference, 32."),
))
