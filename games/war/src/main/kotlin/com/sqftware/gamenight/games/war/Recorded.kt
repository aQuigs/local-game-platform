package com.sqftware.gamenight.games.war

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Three rounds of War, the last of them a war, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 10424, still = 11, "Everyone has a third of the deck, face down. Whoever wins all the cards wins the game.", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"played","seat":0}}""", "Everyone turns over their top card. Ann has an ace, the highest card there is."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"played","seat":1}}""", "Bea has a 7."),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"played","seat":2}}""", "Cy has an 8, so Ann's ace wins the round."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "She takes all three cards."),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"played","seat":0}}""", "The next round. Ann turns over a 4."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"played","seat":1}}""", "This time, Bea has an ace."),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"played","seat":2}}""", "Cy's queen can't beat that."),
    moved(1, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "So Bea takes the cards."),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"played","seat":0}}""", "Ann turns over a jack."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"played","seat":1}}""", "Bea has a 7."),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"played","seat":2}}""", "Cy has a jack too. The highest cards tie, so it's war!"),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"played","seat":0},"word":"Lay face down"}""", "The two who tied each lay three cards face down. Bea stays out of it."),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"played","seat":2},"word":"Lay face down"}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"played","seat":0},"word":"Lay face down"}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"played","seat":2},"word":"Lay face down"}""", "Whoever wins the war takes every card on the table."),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"played","seat":0},"word":"Lay face down"}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"played","seat":2},"word":"Lay face down"}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"played","seat":0}}""", "Then they turn over one more. Ann's is a 9."),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"played","seat":2}}""", "Cy's is a 6, so Ann wins the war!"),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "She takes all 11 cards, even two kings and a queen that Cy had laid face down."),
))
