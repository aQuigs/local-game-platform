package com.sqftware.gamenight.games.rummy

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One hand of Rummy, up to the last card of whoever goes out, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 88, still = 21, "Everyone is dealt seven cards. The first to get rid of them all wins the hand.", listOf(
    moved(0, """{"type":"flip","from":{"name":"discard"},"to":{"name":"hand","seat":0}}""", "Each turn starts with a card. Ann takes the top discard, since it's a third jack."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,6,7],"to":{"name":"meld1"},"word":"Lay meld"}""", "Three of one rank are a set, so she can lay them on the table."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"discard"}}""", "She ends her turn with a discard. The 10 of clubs is the highest card she has."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea leaves the 10 there, and draws from the deck instead."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"discard"}}""", "She discards the queen of diamonds."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "Cy draws a card."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"discard"}}""", "Cy discards the 9 of diamonds."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws the 2 of diamonds. She also has the 4, so she'd like the 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"discard"}}""", "She keeps her pair of 7s too, and discards the 6 of clubs."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws a card."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4],"to":{"name":"discard"}}""", "She discards the 10 of spades."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "Cy draws a card."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[7],"to":{"name":"discard"}}""", "Cy discards the 10 of hearts."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws the 3 of diamonds, just what she needs."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,3,4],"to":{"name":"meld2"},"word":"Lay meld"}""", "Three or more in a row of one suit are a run. She lays the 2, 3 and 4 of diamonds."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"discard"}}""", "She discards a 7, and has one card left."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws a card."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"discard"}}""", "She discards the 8 of clubs."),
    moved(2, """{"type":"flip","from":{"name":"discard"},"to":{"name":"hand","seat":2}}""", "Cy can use that, and takes it."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0,3,7],"to":{"name":"meld3"},"word":"Lay meld"}""", "The three 8s are another set."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"discard"}}""", "The winner will score what the others still hold, so Cy gets rid of a high card."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws the 8 of hearts."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"meld3"}}""", "She may add to anyone's meld, so it goes on Cy's 8s."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"discard"}}""", "Her last card is her discard, and she's out. The others' cards add up to 56, her score."),
))
