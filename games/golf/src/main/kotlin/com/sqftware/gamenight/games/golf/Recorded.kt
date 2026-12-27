package com.sqftware.gamenight.games.golf

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first hole of a game of Golf, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 5897, still = 10, "Six cards each, face down. The lowest score wins, so the high ones have to go.", listOf(
    moved(0, """{"type":"flip","from":{"name":"upper1","seat":0},"to":{"name":"upper1","seat":0}}""", "Everyone starts by turning over two cards. Ann has a 9, worth 9 points."),
    moved(0, """{"type":"flip","from":{"name":"upper2","seat":0},"to":{"name":"upper2","seat":0}}""", "Her second card is a 7."),
    moved(1, """{"type":"flip","from":{"name":"upper2","seat":1},"to":{"name":"upper2","seat":1}}""", "Bea turns over a 5."),
    moved(1, """{"type":"flip","from":{"name":"lower3","seat":1},"to":{"name":"lower3","seat":1}}""", "And a 4. That's a better start than Ann's."),
    moved(0, """{"type":"flip","from":{"name":"discard"},"to":{"name":"drawn","seat":0}}""", "It's Ann's turn. She takes the 9 from the discard pile, rather than draw from the deck."),
    moved(0, """{"type":"play","from":{"name":"drawn","seat":0},"positions":[0],"to":{"name":"lower1","seat":0}}""", "It goes in one column with her other 9. Two of a kind there score nothing."),
    moved(1, """{"type":"flip","from":{"name":"discard"},"to":{"name":"drawn","seat":1}}""", "The card that Ann gave up is an ace. It's worth only 1 point, so Bea takes it."),
    moved(1, """{"type":"play","from":{"name":"drawn","seat":1},"positions":[0],"to":{"name":"upper3","seat":1}}""", "She swaps it for one of her face-down cards, which turns out to be a 5."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":0}}""", "This time, Ann draws from the deck. It's a 7."),
    moved(0, """{"type":"play","from":{"name":"drawn","seat":0},"positions":[0],"to":{"name":"lower2","seat":0}}""", "It goes with her other 7, so that column scores nothing either."),
    moved(1, """{"type":"flip","from":{"name":"discard"},"to":{"name":"drawn","seat":1}}""", "Bea takes the 5 that Ann gave up."),
    moved(1, """{"type":"play","from":{"name":"drawn","seat":1},"positions":[0],"to":{"name":"lower2","seat":1}}""", "That's a pair for her too. But the card she gives up is a 2, the best one there is."),
    moved(0, """{"type":"flip","from":{"name":"discard"},"to":{"name":"drawn","seat":0}}""", "A 2 takes away 2 points, so Ann is happy to have it."),
    moved(0, """{"type":"play","from":{"name":"drawn","seat":0},"positions":[0],"to":{"name":"upper3","seat":0}}""", "She swaps it for a face-down card, a 6."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":1}}""", "Bea draws a 10 from the deck."),
    moved(1, """{"type":"play","from":{"name":"drawn","seat":1},"positions":[0],"to":{"name":"discard"}}""", "She has no use for it, so she discards it."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":0}}""", "Ann draws a jack, which would cost her 10 points."),
    moved(0, """{"type":"play","from":{"name":"drawn","seat":0},"positions":[0],"to":{"name":"discard"}}""", "She discards it too."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":1}}""", "Bea draws a 3."),
    moved(1, """{"type":"play","from":{"name":"drawn","seat":1},"positions":[0],"to":{"name":"upper1","seat":1}}""", "She swaps it for a face-down card, a 6."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":0}}""", "Ann draws an ace."),
    moved(0, """{"type":"play","from":{"name":"drawn","seat":0},"positions":[0],"to":{"name":"lower3","seat":0}}""", "It takes the place of her last face-down card. Now Bea has only one more turn."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":1}}""", "Bea draws a queen, which is no good either."),
    moved(1, """{"type":"play","from":{"name":"drawn","seat":1},"positions":[0],"to":{"name":"discard"}}""", "She discards it, and her last card is turned up. Ann wins this hole, the first of nine."),
))
