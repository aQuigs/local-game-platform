package com.sqftware.gamenight.games.slapjack

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first two jacks of a game, and a wrong slap between them, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 602, still = 6, "The whole deck is dealt out face down. Whoever wins all the cards wins the game.", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", "Everyone turns over their top card in turn, onto one pile in the middle."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"pile"}}""", "None of these is a jack, so everyone waits."),
    moved(3, """{"type":"flip","from":{"name":"deck","seat":3},"to":{"name":"pile"}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", "Ann turns over a 4, and Bea is next."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", "A jack! Whoever slaps it first gets the whole pile."),
    moved(0, """{"type":"take","from":{"name":"pile"},"to":{"name":"deck","seat":0},"word":"Slap"}""", "Ann's hand is there first, and she wins all six cards."),
    moved(2, """{"type":"take","from":{"name":"pile"},"to":{"name":"deck","seat":2},"word":"Slap"}""", "Cy slaps a moment too late, which costs nothing."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", "The cards go under Ann's deck, and Bea starts a new pile."),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"pile"}}""", ""),
    moved(3, """{"type":"flip","from":{"name":"deck","seat":3},"to":{"name":"pile"}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", "An ace is nothing to slap. Only jacks are."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", "Bea turns over a queen."),
    moved(2, """{"type":"take","from":{"name":"pile"},"to":{"name":"deck","seat":2},"word":"Slap"}""", "Cy slaps it. That's not a jack, so Cy has to give Bea a card, since she turned it over."),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"pile"}}""", ""),
    moved(3, """{"type":"flip","from":{"name":"deck","seat":3},"to":{"name":"pile"}}""", "Dee turns over the next jack!"),
    moved(1, """{"type":"take","from":{"name":"pile"},"to":{"name":"deck","seat":1},"word":"Slap"}""", "Bea is the first to slap this one, and wins seven cards."),
))
