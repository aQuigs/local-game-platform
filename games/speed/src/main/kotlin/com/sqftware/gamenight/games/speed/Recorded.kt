package com.sqftware.gamenight.games.speed

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The start of a game of Speed, until both hands are empty for the first time, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 17080, still = 14, "Both have five cards in hand and 15 in a deck. The first to get rid of them all wins.", listOf(
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"left"}}""", "There are no turns. Bea plays a 9 on the 10, since a card has to be one higher or lower."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"left"}}""", "Ann has a 10, which fits on the 9."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"right"}}""", "Bea's 8 goes on the 7. The suit doesn't matter."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"right"}}""", "Ann's 7 goes on the 8."),
    moved(1, """{"type":"flip","from":{"name":"stock","seat":1},"to":{"name":"hand","seat":1}}""", "Bea touches her deck, to draw back up to five cards."),
    moved(0, """{"type":"flip","from":{"name":"stock","seat":0},"to":{"name":"hand","seat":0}}""", "Ann does the same."),
    moved(1, """{"type":"flip","from":{"name":"stock","seat":1},"to":{"name":"hand","seat":1}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"stock","seat":0},"to":{"name":"hand","seat":0}}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4],"to":{"name":"left"}}""", "Bea plays another 9."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"left"}}""", "And Ann another 10."),
    moved(1, """{"type":"flip","from":{"name":"stock","seat":1},"to":{"name":"hand","seat":1}}""", "They draw again."),
    moved(0, """{"type":"flip","from":{"name":"stock","seat":0},"to":{"name":"hand","seat":0}}""", ""),
    moved(0, """{"type":"say","word":"Flip"}""", "Nobody has a card that fits on the 10 or the 7. So both of them press Flip."),
    moved(1, """{"type":"say","word":"Flip"}""", "That turns over two new cards, a 5 and a 6."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"left"}}""", "Ann is quick. She plays a 4 on the 5."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"left"}}""", "Then a 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"left"}}""", "And a 2."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"left"}}""", "Bea plays an ace on that."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"right"}}""", "Ann's 5 goes on the 6."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"left"}}""", "An ace goes next to a king as well as a 2, so Bea can play a king."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"left"}}""", "And a queen."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"left"}}""", "Ann gets her own king in."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"left"}}""", "Bea has another queen."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"left"}}""", "And another king. Now both hands are empty, and there are 12 cards left in each deck."),
    moved(0, """{"type":"flip","from":{"name":"stock","seat":0},"to":{"name":"hand","seat":0}}""", "They fill up their hands, and race on until one of them has no cards left."),
    moved(1, """{"type":"flip","from":{"name":"stock","seat":1},"to":{"name":"hand","seat":1}}""", ""),
))
