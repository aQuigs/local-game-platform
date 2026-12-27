package com.sqftware.gamenight.games.jiujitsu

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first four prizes of a game, one of them won with a 2, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 192, still = 7, "Everyone has the same 13 cards, to bid for 13 prizes. The prizes are worth points.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6],"to":{"name":"bid","seat":0},"word":"Bid"}""", "The first prize is a 7, worth 7 points. Ann bids an 8, face down."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4],"to":{"name":"bid","seat":1},"word":"Bid"}""", "The others lay down a card in secret too."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[8],"to":{"name":"bid","seat":2},"word":"Bid"}""", "All the bids are turned up at once. Cy's 10 is the highest, so it wins the prize."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"turnedUp"}]}""", "Cy scores 7, but can't bid that 10 again. Each card can be used only once."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"bid","seat":0},"word":"Bid"}""", "A king, worth 13. Ann expects the others to bid high, so she saves her good cards."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[10],"to":{"name":"bid","seat":1},"word":"Bid"}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[10],"to":{"name":"bid","seat":2},"word":"Bid"}""", "Two kings! Bids that tie cancel out, so Ann wins the best prize of all with a 2."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"turnedUp"}]}""", "She has 13 points, and still has her own king."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[10],"to":{"name":"bid","seat":0},"word":"Bid"}""", "The next prize is only a 2. Ann bids her ace, which is the lowest card."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"bid","seat":1},"word":"Bid"}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"bid","seat":2},"word":"Bid"}""", "Cy bids a 3, so a 4 is enough for Bea to win 2 points."),
    moved(1, """{"type":"say","word":"Collect","at":[{"name":"turnedUp"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[9],"to":{"name":"bid","seat":0},"word":"Bid"}""", "A queen, worth 12. The other kings are spent, so nothing can beat Ann's."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[9],"to":{"name":"bid","seat":1},"word":"Bid"}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[9],"to":{"name":"bid","seat":2},"word":"Bid"}""", "Bea and Cy knew that too, so they each gave up just an ace."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"turnedUp"}]}""", "Ann leads with 25 points. Whoever has the most after all 13 prizes wins."),
))
