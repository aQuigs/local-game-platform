package com.sqftware.gamenight.games.canasta

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first two turns each of a hand of Canasta, in which partners make a canasta, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 106846, still = 12, "Ann and Cy are partners. They score for cards of one rank, laid in melds they share.", listOf(
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1},"word":"Draw"}""", "Bea starts with a card from the draw pile."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[10],"to":{"name":"discard"}}""", "She ends her turn by discarding a card, the 6 of spades."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2},"word":"Draw"}""", "Cy draws a card."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[6],"to":{"name":"discard"}}""", "Cy discards the 4 of diamonds."),
    moved(3, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":3},"word":"Draw"}""", "Dee draws a card."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[2],"to":{"name":"discard"}}""", "Dee discards the 5 of spades."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2,9],"to":{"name":"meld1"},"word":"Take the pile"}""", "Ann has two 5s. Laying them with the top discard lets her take the whole pile."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1,2,4,6],"to":{"name":"meld3"}}""", "A team's first melds have to come to 50 points. Three 10s and a wild 2 make it 65."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6],"to":{"name":"discard"}}""", "Now the rest of the pile is hers, with a second king. She discards the 6 of spades."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1},"word":"Draw"}""", "Bea draws a card."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[7],"to":{"name":"discard"}}""", "She discards the 7 of hearts."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2},"word":"Draw"}""", "Cy draws a card."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3,5,8,10],"to":{"name":"meld1"}}""", "Cy adds three 5s and a 2. That's seven cards, a canasta: 300 more points for the team."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"meld3"}}""", "It would be 500 without a wild card. Cy adds a 10 to Ann's 10s, too."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[6],"to":{"name":"discard"}}""", "Cy discards the 9 of spades."),
    moved(3, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":3},"word":"Draw"}""", "Dee draws a card."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[2],"to":{"name":"discard"}}""", "Dee discards a black three. Ann can't take the pile with that on top."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0},"word":"Draw"}""", "So she draws, and gets a third king."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2,5,7],"to":{"name":"meld4"}}""", "She lays the kings as another meld."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"discard"}}""", "She discards an 8. Now that they have a canasta, either can end the hand by running out."),
))
