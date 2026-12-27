package com.sqftware.gamenight.games.spoons

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first round of Spoons, up to the one who gets none, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 2600, still = 15, "Everyone holds four cards, and wants four of a kind. Three players have only two spoons.", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "There are no turns. Ann is the dealer, so she draws from the deck: a 2."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"passed","seat":1},"word":"Pass"}""", "She'll collect aces, since she has two. So she passes her king to Bea, face down."),
    moved(1, """{"type":"flip","from":{"name":"passed","seat":1},"to":{"name":"hand","seat":1}}""", "Bea draws the card she was passed."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann doesn't wait for the others. She draws again, and it's a third ace."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"passed","seat":2},"word":"Pass"}""", "Bea passes a card to Cy."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"passed","seat":1},"word":"Pass"}""", "Ann passes her 6 to Bea."),
    moved(2, """{"type":"flip","from":{"name":"passed","seat":2},"to":{"name":"hand","seat":2}}""", "Cy draws what Bea passed."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"discards"},"word":"Pass"}""", "After Cy comes the dealer, who has the deck. So Cy's card goes on the discards."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws a 5."),
    moved(1, """{"type":"flip","from":{"name":"passed","seat":1},"to":{"name":"hand","seat":1}}""", "Bea draws the 6 Ann passed her."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"passed","seat":1},"word":"Pass"}""", "Ann passes the 2, as only an ace is any use to her now."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"passed","seat":2},"word":"Pass"}""", "The cards keep going around."),
    moved(2, """{"type":"flip","from":{"name":"passed","seat":2},"to":{"name":"hand","seat":2}}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"discards"},"word":"Pass"}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "There's the fourth ace. Four of a kind lets Ann grab a spoon."),
    moved(0, """{"type":"take","from":{"name":"spoons"},"to":{"name":"spoon","seat":0}}""", "She takes one. Now everyone may grab, whatever they hold."),
    moved(1, """{"type":"take","from":{"name":"spoons"},"to":{"name":"spoon","seat":1}}""", "Bea gets the last one. Cy has no spoon and is out, and the other two play another round."),
))
