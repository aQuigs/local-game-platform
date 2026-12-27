package com.sqftware.gamenight.games.euchre

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole hand of Euchre, in which both black jacks are trumps and Ann and Cy take the tricks they need, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 8, still = 8, "Ann and Cy are partners, against Bea and Dee. Everyone has 5 cards.", listOf(
    moved(1, """{"type":"say","word":"Pass"}""", "The king of clubs is turned up. Bea could make clubs trump, but she passes."),
    moved(2, """{"type":"say","word":"Order up"}""", "Cy makes clubs trump. The king goes to the dealer, who is Cy's partner, Ann."),
    moved(2, """{"type":"say","word":"With partner"}""", "Cy could play alone for more points, but keeps Ann in. They need three tricks of five."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"undealt"},"word":"Discard"}""", "Ann takes the king, and gets rid of the jack of hearts, her least useful card."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played","seat":1}}""", "Bea leads the 10 of hearts. Everyone has to play a heart if they have one."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[4],"to":{"name":"played","seat":2}}""", "Cy plays the ace, the highest heart."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[0],"to":{"name":"played","seat":3}}""", "Dee has no hearts, so Dee can trump. The jack of trump is the highest card of all."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Ann has no hearts either. Nothing beats that jack, so she plays her lowest club."),
    moved(3, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "Dee wins the trick, and leads the next."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[3],"to":{"name":"played","seat":3}}""", "Dee leads the queen of diamonds."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Ann has to follow suit too. Her ace is the highest diamond."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played","seat":1}}""", "Bea follows with the 9."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"played","seat":2}}""", "Cy has no diamonds, but Ann is winning, so there's no need to trump."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "Ann takes the trick. If she and Cy don't get three, the others score 2 points."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "The other black jack, of spades, counts as a club too. Nothing left can beat it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played","seat":1}}""", "Bea has no clubs, so she can play any card."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"played","seat":2}}""", "Cy follows with a club, the 9."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[2],"to":{"name":"played","seat":3}}""", "Dee has no clubs left either, so Ann wins."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "That's two tricks for Ann and Cy."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Bea and Dee are out of clubs and can't trump, so Ann leads the ace of spades."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played","seat":1}}""", "Bea follows with the 10."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"played","seat":2}}""", "Cy plays the queen."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[1],"to":{"name":"played","seat":3}}""", "The ace beats Dee's king. That's three tricks, just what Ann and Cy needed."),
    moved(0, """{"type":"say","word":"Quick end"}""", "The last trick can't change the score, so Ann ends the hand. They score 1 point."),
))
