package com.sqftware.gamenight.games.tens

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole round of Tens, which Ann ends by playing her last two cards on her own 8, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 1116, still = 4, "Everyone starts with 10 cards, and wants to be the first to have none left.", listOf(
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0,6],"to":{"name":"pile0"}}""", "Cards have to add up to the top card of a stack. Cy plays a 2 and an 8 on a 10."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,2,3,6],"to":{"name":"pile1"}}""", "An ace is 1, so two aces, a 2 and a 6 make 10 too. Ann is rid of four cards at once."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,1,7],"to":{"name":"pile2"}}""", "The highest card always goes on top. Now this stack takes 7, not 10."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[4],"to":{"name":"pile2"}}""", "A single card is enough if it matches. Cy plays a 7 on the 7."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1,2],"to":{"name":"pile2"}}""", "Ann's 3 and 4 make 7 as well. They leave a 4 on top."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,1,3],"to":{"name":"pile3"}}""", "Bea plays two 3s and a 4 on the last of the 10s."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"pile1"}}""", "Cy matches the 6 on the second stack."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"pile0"}}""", "Ann has an ace, a 7 and two 8s left. One 8 goes on the 8."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"pile2"}}""", "Bea matches one of the 4s."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"pile1"}}""", "Cy has another 6."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"pile0"}}""", "Ann plays her other 8. If it's still on top next turn, her ace and 7 fit on it."),
    moved(1, """{"type":"say","word":"Draw","at":[{"name":"deck"}]}""", "Bea draws a card instead of playing, and that ends her turn."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"pile1"}}""", "Cy plays a third 6, and leaves the 8 alone."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,1],"to":{"name":"pile0"}}""", "The ace and the 7 make 8, and Ann has no cards left. That ends the round."),
    moved(0, """{"type":"say","word":"Next round"}""", "The others score what they still hold: 26 points for Bea, and 32 for Cy."),
    moved(1, """{"type":"say","word":"Next round"}""", "Whoever gets to 100 points is out, and the last player left wins the game."),
))
