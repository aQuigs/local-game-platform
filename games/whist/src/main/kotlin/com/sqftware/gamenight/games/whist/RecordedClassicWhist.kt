package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first five tricks of a hand of Classic Whist, in which Cy trumps a trick and so does Dee, for a newcomer to watch. */
internal val recordedClassicWhist = Recording(seats = 4, seed = 11, still = 14, "Everyone has 13 cards. Ann's last one lies face up. It's a heart, so hearts are trump.", listOf(
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[9],"to":{"name":"played","seat":1}}""", "Ann and Cy are partners, against Bea and Dee. Bea leads the king of clubs."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"played","seat":2}}""", "Everyone has to play a club if they have one. Cy's ace beats the king."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[11],"to":{"name":"played","seat":3}}""", "Dee can't beat an ace, so Dee plays the lowest club."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[8],"to":{"name":"played","seat":0}}""", "Ann now has the 2 of hearts in her hand again. She follows with the 3 of clubs."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "Cy takes the trick, and leads the next."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[6],"to":{"name":"played","seat":2}}""", "Cy leads the 9 of spades."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[4],"to":{"name":"played","seat":3}}""", "Dee plays low, and leaves it to Bea, Dee's partner, who plays last."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"played","seat":0}}""", "Ann wants this trick for her side, and plays her king. Only the ace could beat it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played","seat":1}}""", "Bea plays the 6, so Ann wins."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "Partners count their tricks together. That's two for Ann and Cy."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6],"to":{"name":"played","seat":0}}""", "The 9 may have been Cy's only spade, so Ann leads spades again."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"played","seat":1}}""", "Bea follows with the 8."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[8],"to":{"name":"played","seat":2}}""", "It was. With no spades left, Cy can trump. Any heart beats every other suit."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[9],"to":{"name":"played","seat":3}}""", "Dee still has spades, so Dee can't answer with a higher heart."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "That's three tricks."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"played","seat":2}}""", "Cy leads the ace of diamonds, the highest of its suit."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[2],"to":{"name":"played","seat":3}}""", "Dee follows with the 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Ann keeps her king for later, and plays the 10."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[9],"to":{"name":"played","seat":1}}""", "Bea can't beat the ace either."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "That's four."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"played","seat":2}}""", "Cy leads diamonds again, but a low one."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[3],"to":{"name":"played","seat":3}}""", "Now Dee is the one with none left, and trumps with the 3 of hearts."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "Ann still has a diamond, so she has to follow. Her king loses to a 3."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played","seat":1}}""", "Dee wins. A side's first six tricks score nothing, and every one after scores a point."),
))
