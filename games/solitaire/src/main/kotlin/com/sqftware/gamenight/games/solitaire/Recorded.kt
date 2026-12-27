package com.sqftware.gamenight.games.solitaire

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first moves of a deal that goes well, up to the third ace that goes home, for a newcomer to watch. */
internal val recorded = Recording(seats = 1, seed = 432, still = 14, "Get every card home: four piles at the top, each a suit in order from ace to king.", listOf(
    moved(0, """{"type":"play","from":{"name":"column6","seat":0},"positions":[6],"to":{"name":"home0","seat":0}}""", "Each pile starts with an ace. This one lay on a red 8, which is turned up now."),
    moved(0, """{"type":"play","from":{"name":"column2","seat":0},"positions":[2],"to":{"name":"home0","seat":0}}""", "The 2 of diamonds goes on the ace, and a 9 is turned up."),
    moved(0, """{"type":"play","from":{"name":"column5","seat":0},"positions":[5],"to":{"name":"column3","seat":0}}""", "In the columns, a card goes on one a rank higher, of the other color: a 6 on a red 7."),
    moved(0, """{"type":"play","from":{"name":"column6","seat":0},"positions":[5],"to":{"name":"column2","seat":0}}""", "The red 8 goes on a black 9. Each hidden card turned up is one more to play with."),
    moved(0, """{"type":"play","from":{"name":"column5","seat":0},"positions":[4],"to":{"name":"column6","seat":0}}""", "The black 8 goes on the red 9, and another ace is turned up."),
    moved(0, """{"type":"play","from":{"name":"column5","seat":0},"positions":[3],"to":{"name":"home1","seat":0}}""", "It starts a second pile at the top. Under it lay the 3 of diamonds."),
    moved(0, """{"type":"play","from":{"name":"column5","seat":0},"positions":[2],"to":{"name":"home0","seat":0}}""", "The 3 can go right home."),
    moved(0, """{"type":"play","from":{"name":"column4","seat":0},"positions":[4],"to":{"name":"home0","seat":0}}""", "So can the 4 of diamonds."),
    moved(0, """{"type":"play","from":{"name":"column6","seat":0},"positions":[4],"to":{"name":"column0","seat":0}}""", "The red 9 goes on a black 10, and the 8 on top of it goes along."),
    moved(0, """{"type":"play","from":{"name":"column1","seat":0},"positions":[1],"to":{"name":"column4","seat":0}}""", "The 5 of clubs goes on the red 6."),
    moved(0, """{"type":"play","from":{"name":"column4","seat":0},"positions":[3],"to":{"name":"column6","seat":0}}""", "Now both go on the black 7, and a jack is turned up."),
    moved(0, """{"type":"play","from":{"name":"column4","seat":0},"positions":[2],"to":{"name":"column1","seat":0}}""", "The jack goes on the queen, and a king is turned up."),
    moved(0, """{"type":"play","from":{"name":"column0","seat":0},"positions":[0],"to":{"name":"column1","seat":0}}""", "Three cards move onto the jack, and leave an empty column."),
    moved(0, """{"type":"play","from":{"name":"column4","seat":0},"positions":[1],"to":{"name":"column0","seat":0}}""", "Only a king may go there, and Ann has one to put in it."),
    moved(0, """{"type":"play","from":{"name":"column3","seat":0},"positions":[3],"to":{"name":"column1","seat":0}}""", "The 7 and 6 go on the 8, so this column now runs from the queen down to the 6."),
    moved(0, """{"type":"play","from":{"name":"column3","seat":0},"positions":[2],"to":{"name":"column6","seat":0}}""", "The red 4 goes on the black 5."),
    moved(0, """{"type":"play","from":{"name":"column6","seat":0},"positions":[3],"to":{"name":"column2","seat":0}}""", "All four cards from the black 7 down go on the red 8, in one move."),
    moved(0, """{"type":"play","from":{"name":"column4","seat":0},"positions":[0],"to":{"name":"column2","seat":0}}""", "The 3 of clubs goes on the red 4, to empty its column for the next king."),
    moved(0, """{"type":"play","from":{"name":"column3","seat":0},"positions":[1],"to":{"name":"column4","seat":0}}""", "That's the king of diamonds, which lay on a queen."),
    moved(0, """{"type":"play","from":{"name":"column3","seat":0},"positions":[0],"to":{"name":"column0","seat":0}}""", "The queen goes on the black king."),
    moved(0, """{"type":"play","from":{"name":"column1","seat":0},"positions":[0],"to":{"name":"column4","seat":0}}""", "Now seven cards go on the red king at once, the whole column from the queen down."),
    moved(0, """{"type":"flip","from":{"name":"stock","seat":0},"to":{"name":"drawn","seat":0}}""", "No move on the table turns up another card, so Ann taps the deck. It's an ace."),
    moved(0, """{"type":"play","from":{"name":"drawn","seat":0},"positions":[0],"to":{"name":"home2","seat":0}}""", "The third ace goes home. Ann wins once all 52 cards are there."),
))
