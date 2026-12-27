package com.sqftware.gamenight.games.phase10

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One hand of Phase 10, in which two of three players make their first phase, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 59477, still = 8, "Everyone is dealt 10 cards, and has 10 phases to make. The first is two sets of three.", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Each turn starts with a card. The red 3 is no use to Ann, so she draws from the deck."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"hand","seat":1},"word":"Skip"}""", "She ends her turn by discarding a skip. She picks Bea, who will miss a turn."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "So it's Cy's turn already. Cy draws a card."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3,8,10],"to":{"name":"laid20"},"word":"Lay set of 3"}""", "Cy lays three 7s, which are a set. Their colors don't matter."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1,2,6],"to":{"name":"laid21"},"word":"Lay set of 3"}""", "Two 6s and a wild, which stands for any card, make another. That's phase 1 for Cy."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"discard"},"word":"Discard"}""", "Cy discards the red 11."),
    moved(0, """{"type":"flip","from":{"name":"discard"},"to":{"name":"hand","seat":0}}""", "Ann already has two 11s, so she takes it."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6,7,10],"to":{"name":"laid00"},"word":"Lay set of 3"}""", "She lays her first set."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,1,2],"to":{"name":"laid01"},"word":"Lay set of 3"}""", "Her wild goes with two 10s, so Ann has made phase 1 too."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1,3],"to":{"name":"laid20"},"word":"Hit"}""", "Now she can hit, which is to add cards to any set on the table. Her 7s go on Cy's."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"laid21"},"word":"Hit"}""", "Her 6 goes as well."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"discard"},"word":"Discard"}""", "She discards the 8, and has only one card left."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea is back, and draws a card. She can't lay two sets yet, so she can't hit either."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[6],"to":{"name":"discard"},"word":"Discard"}""", "Whatever she holds at the end counts against her. A 10 costs 10 points, so it goes."),
    moved(2, """{"type":"flip","from":{"name":"discard"},"to":{"name":"hand","seat":2}}""", "Cy takes the 10, since it can go on Ann's."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0,4],"to":{"name":"laid01"},"word":"Hit"}""", "Cy had another, and hits with both."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"discard"},"word":"Discard"}""", "Cy discards the red 8, and has two cards left."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws the green 7."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"laid20"},"word":"Hit"}""", "It goes on Cy's set too."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"discard"},"word":"Discard"}""", "Her last card is gone. Bea gets 60 bad points, and Cy 10. Only Bea is still on phase 1."),
))
